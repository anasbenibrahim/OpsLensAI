package com.opslens.api.auth.config;

import com.opslens.api.auth.entity.Role;
import com.opslens.api.auth.entity.User;
import com.opslens.api.auth.repository.RoleRepository;
import com.opslens.api.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(RoleRepository roleRepository,
                      UserRepository userRepository,
                      PasswordEncoder passwordEncoder) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seedRole("USER");
        seedRole("ADMIN");

        if (!userRepository.existsByEmail("admin@opslens.ai")) {
            Role adminRole = roleRepository.findByName("ADMIN").orElseThrow();
            Role userRole = roleRepository.findByName("USER").orElseThrow();

            User admin = new User();
            admin.setEmail("admin@opslens.ai");
            admin.setPassword(passwordEncoder.encode("Admin@12345"));
            admin.setFullName("OpsLens Admin");
            admin.setEnabled(true);
            admin.setRoles(Set.of(adminRole, userRole));
            userRepository.save(admin);

            log.info("Seeded default admin user: admin@opslens.ai / Admin@12345");
        }
    }

    private void seedRole(String name) {
        roleRepository.findByName(name).orElseGet(() -> {
            Role role = new Role(name);
            Role saved = roleRepository.save(role);
            log.info("Seeded role: {}", name);
            return saved;
        });
    }
}