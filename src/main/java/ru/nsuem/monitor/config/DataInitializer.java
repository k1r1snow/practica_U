package ru.nsuem.monitor.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import ru.nsuem.monitor.model.Role;
import ru.nsuem.monitor.model.User;
import ru.nsuem.monitor.repository.UserRepository;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String defaultAdminUsername;
    private final String defaultAdminPassword;
    private final String defaultUserUsername;
    private final String defaultUserPassword;

    public DataInitializer(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${monitor.seed.admin-username:admin}") String defaultAdminUsername,
            @Value("${monitor.seed.admin-password:admin123}") String defaultAdminPassword,
            @Value("${monitor.seed.user-username:viewer}") String defaultUserUsername,
            @Value("${monitor.seed.user-password:viewer123}") String defaultUserPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.defaultAdminUsername = defaultAdminUsername;
        this.defaultAdminPassword = defaultAdminPassword;
        this.defaultUserUsername = defaultUserUsername;
        this.defaultUserPassword = defaultUserPassword;
    }

    @Override
    public void run(String... args) {
        if (!userRepository.existsByUsername(defaultAdminUsername)) {
            userRepository.save(new User(
                    defaultAdminUsername,
                    passwordEncoder.encode(defaultAdminPassword),
                    Role.ROLE_ADMIN));
            log.info("Initialized default ADMIN user '{}'", defaultAdminUsername);
        }
        if (!userRepository.existsByUsername(defaultUserUsername)) {
            userRepository.save(new User(
                    defaultUserUsername,
                    passwordEncoder.encode(defaultUserPassword),
                    Role.ROLE_USER));
            log.info("Initialized default USER account '{}'", defaultUserUsername);
        }
    }
}
