package com.example.warehouse360.security;

import com.example.warehouse360.exception.DuplicateResourceException;
import com.example.warehouse360.exception.InvalidOperationException;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
class AccountService implements UserDetailsService {
    private final AccountRepository accounts;
    private final PasswordEncoder passwords;

    AccountService(AccountRepository accounts, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        Account account = accounts.findById(normalize(email))
                .orElseThrow(() -> new UsernameNotFoundException("Account not found"));
        return User.withUsername(account.email())
                .password(account.passwordHash())
                .roles(account.role().name())
                .build();
    }

    void registerStaff(String email, String password) {
        createAccount(normalize(email), password, Account.Role.STAFF);
    }

    @Bean
    ApplicationRunner bootstrapAdmin(Environment environment) {
        return args -> {
            String email = normalize(environment.getProperty("WAREHOUSE360_ADMIN_EMAIL", ""));
            String password = environment.getProperty("WAREHOUSE360_ADMIN_PASSWORD", "");
            if (email.isEmpty() && password.isEmpty()) {
                return;
            }
            if (email.length() > 254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
                throw new IllegalStateException("WAREHOUSE360_ADMIN_EMAIL must be a valid email address");
            }
            var existing = accounts.findById(email);
            if (existing.isEmpty()) {
                createAccount(email, password, Account.Role.ADMIN);
            } else if (existing.get().role() != Account.Role.ADMIN) {
                throw new IllegalStateException("The configured administrator email belongs to a staff account");
            }
        };
    }

    private void createAccount(String email, String password, Account.Role role) {
        if (password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidOperationException("Passwords must have at least 12 characters and fit within 72 UTF-8 bytes");
        }
        try {
            accounts.saveAndFlush(new Account(email, passwords.encode(password), role));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("An account with this email already exists");
        }
    }

    private String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
