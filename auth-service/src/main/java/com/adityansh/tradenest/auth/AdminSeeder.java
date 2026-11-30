package com.adityansh.tradenest.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates an ADMIN (and optional demo user) from environment variables. Nothing is created by default. */
@Component
public class AdminSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String adminUser;
    private final String adminPassword;
    private final boolean seedDemo;

    public AdminSeeder(UserRepository users, PasswordEncoder encoder,
                       @Value("${tradenest.admin.username:}") String adminUser,
                       @Value("${tradenest.admin.password:}") String adminPassword,
                       @Value("${tradenest.seed-demo:false}") boolean seedDemo) {
        this.users = users;
        this.encoder = encoder;
        this.adminUser = adminUser;
        this.adminPassword = adminPassword;
        this.seedDemo = seedDemo;
    }

    @Override
    public void run(String... args) {
        if (!adminUser.isBlank() && adminPassword.length() >= 8 && users.findByUsername(adminUser.toLowerCase()).isEmpty()) {
            create(adminUser.toLowerCase(), adminPassword, "Administrator", "ADMIN");
            log.info("Created admin user '{}'", adminUser);
        }
        if (seedDemo && users.findByUsername("demo").isEmpty()) {
            create("demo", "Demo@1234", "Demo Trader", "USER");
            log.info("Created demo user 'demo' (password Demo@1234) - do not enable SEED_DEMO in production");
        }
    }

    private void create(String username, String password, String name, String role) {
        User u = new User();
        u.setUsername(username);
        u.setPassword(encoder.encode(password));
        u.setName(name);
        u.setRole(role);
        users.save(u);
    }
}
