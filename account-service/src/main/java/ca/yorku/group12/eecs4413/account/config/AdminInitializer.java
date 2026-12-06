package ca.yorku.group12.eecs4413.account.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import ca.yorku.group12.eecs4413.account.entity.Account;
import ca.yorku.group12.eecs4413.account.entity.Role;
import ca.yorku.group12.eecs4413.account.entity.AccountStatus;
import ca.yorku.group12.eecs4413.account.repository.AccountRepository;

@Configuration
public class AdminInitializer {

    @Bean
    public CommandLineRunner createAdmin(AccountRepository accountRepository, PasswordEncoder passwordEncoder) {

        return args -> {

            // Create the first admin account once, when starting with a new database.
            if (!accountRepository.findAllByRole(Role.ADMIN).isEmpty()) {
                return;
            }

            String adminPassword = System.getenv("ADMIN_PASSWORD");

            if (adminPassword == null || adminPassword.isBlank()) {
                throw new IllegalStateException(
                    "ADMIN_PASSWORD environment variable is not configured."
                );
            }

            Account admin = new Account(
                "System",
                "Administrator",
                "admin@laundromat.com",
                passwordEncoder.encode(adminPassword),
                Role.ADMIN,
                AccountStatus.ACTIVE
            );

            Account saved = accountRepository.save(admin);
            System.out.println("Built-in ADMIN account created. ID: " + saved.getAccountID());
        };
    }
}
