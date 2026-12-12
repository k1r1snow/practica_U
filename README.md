# Service Monitor — Система мониторинга доступности веб-сервисов

Сервис периодического мониторинга доступности веб-приложений, отдающих состояние в формате **Spring Boot Actuator Health** (`{"status": "UP|DOWN"}`), с хранением пользователей, конфигурации и истории проверок в **PostgreSQL** и предоставлением REST API статистики в формате JSON.

Проект выполнен в рамках учебной практики по ПМ.11 «Разработка, администрирование и защита баз данных» (Вариант 1).

---

## Возможности системы

- **Авторизация и разграничение ролей (пользователи в БД)**:
  - хранение учётных записей в таблице `users` с хэшированием паролей алгоритмом **BCrypt**;
  - поддержка **JWT Bearer-токенов** (`POST /api/auth/login`, `POST /api/auth/register`) и **HTTP Basic Auth**;
  - ролевая модель: `ROLE_ADMIN` (управление списком приложений + просмотр статистики) и `ROLE_USER` (просмотр статистики).
- **API конфигурирования отслеживаемых сервисов (`/api/admin/apps`)**:
  - добавление, просмотр, изменение, удаление приложений и ручной запуск внеочередной проверки.
- **Периодический опрос по cron (`@Scheduled`)**:
  - поддержка формата [Spring Boot Actuator Health](https://docs.spring.io/spring-boot/api/rest/actuator/health.html) (включая обработку HTTP 503 с JSON-телом `{"status": "DOWN", "components": ...}`);
  - классификация причин недоступности: `REPORTED_DOWN`, `TIMEOUT`, `CONNECTION_ERROR`, `HTTP_4XX`, `HTTP_5XX`, `INVALID_RESPONSE`, `UNKNOWN_ERROR`;
  - автоматическое открытие, продление и закрытие интервалов простоя (`downtime_periods`).
- **API статистики в JSON (`/api/stats`)**:
  - расчёт процента доступности за произвольный период (`GET /api/stats/uptime?from=...&to=...`);
  - получение всех периодов недоступности за период с указанием причины (`GET /api/stats/downtimes?from=...&to=...`);
  - история отдельных проверок (`GET /api/stats/checks?from=...&to=...`) и сводка по категориям отказов (`failureBreakdown`).

---

## Стек технологий

- **Язык**: Java 21 (совместим с JDK 21+)
- **Фреймворк**: Spring Boot 3.5 (Web, Data JPA, Security, Validation, Actuator)
- **СУБД**: PostgreSQL 16 (профиль `demo` и тесты используют H2 в режиме совместимости с PostgreSQL)
- **Безопасность**: Spring Security, BCrypt, JJWT (HS256)
- **Сборка**: Apache Maven 3.9+
- **Контейнеризация**: Docker, Docker Compose

---

## Структура репозитория

```text
service-monitor/
├── pom.xml                        # Конфигурация сборки Maven и зависимости
├── Dockerfile                     # Сборка Docker-образа приложения
├── docker-compose.yml             # Запуск PostgreSQL 16 + Service Monitor
├── README.md                      # Инструкция по установке и запуску
├── sql/
│   └── schema.sql                 # SQL-скрипт создания таблиц и индексов PostgreSQL
├── docs/
│   └── api-examples.md            # Подробные примеры curl-запросов и JSON-ответов
└── src/
    ├── main/
    │   ├── java/ru/nsuem/monitor/
    │   │   ├── config/            # SecurityConfig, DataInitializer
    │   │   ├── controller/        # Auth, AdminApp, Stats, DemoTarget, ExceptionHandler
    │   │   ├── dto/               # DTO-модели запросов и ответов API
    │   │   ├── model/             # JPA-сущности (users, apps, health_checks, downtime_periods)
    │   │   ├── repository/        # Spring Data JPA репозитории
    │   │   ├── security/          # JwtService, JwtAuthenticationFilter, UserDetailsService
    │   │   └── service/           # HealthProbeClient, HealthCheckScheduler, StatisticsService
    │   └── resources/
    │       ├── application.yml        # Основная конфигурация (PostgreSQL)
    │       └── application-demo.yml   # Автономный демо-профиль (H2 + эмулятор целей)
    └── test/                          # Модульные и интеграционные тесты (JUnit 5 + MockMvc)
```

---

## Инструкция по запуску

### Способ 1. Локальный запуск с PostgreSQL

1. **Клонируйте репозиторий**:
   ```bash
   git clone https://github.com/k1r1snow/practica_U.git
   cd practica_U
   ```

2. **Создайте базу данных и пользователя в PostgreSQL**:
   ```sql
   CREATE DATABASE service_monitor;
   CREATE USER monitor_user WITH PASSWORD 'monitor_pass';
   GRANT ALL PRIVILEGES ON DATABASE service_monitor TO monitor_user;
   ```

3. **Примените SQL-скрипт создания таблиц**:
   ```bash
   psql -U monitor_user -d service_monitor -f sql/schema.sql
   ```

4. **Настройте параметры подключения** в `src/main/resources/application.yml` (или через переменные окружения `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `MONITOR_CRON`, `JWT_SECRET`).

5. **Запустите приложение**:
   ```bash
   mvn spring-boot:run
   ```
   При первом запуске `DataInitializer` автоматически создаст учётные записи по умолчанию (если их ещё нет в БД):
   - Администратор: `admin` / `admin123` (`ROLE_ADMIN`)
   - Пользователь API: `viewer` / `viewer123` (`ROLE_USER`)

### Способ 2. Запуск через Docker Compose

```bash
docker compose up --build
```
PostgreSQL 16 автоматически применит `sql/schema.sql`, после чего стартует контейнер приложения на порту `8080`.

### Способ 3. Быстрый локальный демо-режим (без внешней БД)

Для быстрой проверки API и встроенного эмулятора целевых сервисов (`/demo/target/...`):
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

### Запуск автотестов

```bash
mvn test
```

---

## Примеры работы с API (`curl`)

### 1. Получение JWT-токена администратора
```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}' | jq -r '.token')
```

### 2. Добавление приложения на мониторинг (только `ROLE_ADMIN`)
```bash
curl -X POST http://localhost:8080/api/admin/apps \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "payment-service",
    "healthUrl": "http://localhost:8080/actuator/health",
    "description": "Платёжный микросервис",
    "timeoutMs": 3000,
    "enabled": true
  }'
```

### 3. Внеочередная проверка состояния приложения
```bash
curl -X POST http://localhost:8080/api/admin/apps/1/check \
  -H "Authorization: Bearer $TOKEN"
```

### 4. Получение процента доступности за период
```bash
curl "http://localhost:8080/api/stats/uptime?from=2026-12-10T00:00:00Z&to=2026-12-12T23:59:59Z" \
  -H "Authorization: Bearer $TOKEN"
```

### 5. Получение периодов недоступности за период
```bash
curl "http://localhost:8080/api/stats/downtimes?from=2026-12-10T00:00:00Z&to=2026-12-12T23:59:59Z" \
  -H "Authorization: Bearer $TOKEN"
```

Подробные примеры запросов и ответов (включая сценарии `DOWN`, `TIMEOUT`, `HTTP_5XX`, `CONNECTION_ERROR`, `INVALID_RESPONSE` и ошибки авторизации `401`/`403`) приведены в файле [docs/api-examples.md](docs/api-examples.md).
