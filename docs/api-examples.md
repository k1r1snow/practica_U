# Примеры запросов и ответов REST API

## 1. Аутентификация (`POST /api/auth/login`)

Запрос:
```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'
```

Ответ (`200 OK`):
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresInMs": 86400000,
  "username": "admin",
  "role": "ROLE_ADMIN"
}
```

## 2. Регистрация пользователя (`POST /api/auth/register`)

Запрос:
```bash
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"analyst","password":"password123"}'
```

## 3. Конфигурирование приложений (`ROLE_ADMIN`)

Добавление приложения (`POST /api/admin/apps`):
```bash
curl -s -X POST http://localhost:8080/api/admin/apps \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "orders-service",
    "healthUrl": "http://localhost:8080/demo/target/up/actuator/health",
    "description": "Сервис обработки заказов",
    "timeoutMs": 2000,
    "enabled": true
  }'
```

Попытка добавления обычным пользователем (`ROLE_USER`) возвращает `403 Forbidden`:
```json
{
  "timestamp": "2026-12-12T12:00:00Z",
  "status": 403,
  "error": "Forbidden",
  "message": "Administrator role is required to perform this action",
  "path": "/api/admin/apps"
}
```

## 4. Статистика доступности (`GET /api/stats/uptime`)

```bash
curl -s "http://localhost:8080/api/stats/uptime?from=2026-12-12T00:00:00Z&to=2026-12-12T23:59:59Z" \
  -H "Authorization: Bearer $TOKEN"
```

## 5. Периоды недоступности (`GET /api/stats/downtimes`)

```bash
curl -s "http://localhost:8080/api/stats/downtimes?from=2026-12-12T00:00:00Z&to=2026-12-12T23:59:59Z" \
  -H "Authorization: Bearer $TOKEN"
```
