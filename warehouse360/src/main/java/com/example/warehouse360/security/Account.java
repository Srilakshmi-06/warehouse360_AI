package com.example.warehouse360.security;

import jakarta.persistence.*;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "warehouse_accounts")
public class Account implements Persistable<String> {
    public enum Role { ADMIN, STAFF }

    @Id
    @Column(length = 254)
    private String email;

    @Column(nullable = false, length = 60)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Role role;

    @Transient
    private boolean newAccount = true;

    @Override
    public String getId() { return email; }

    @Override
    public boolean isNew() { return newAccount; }

    @PostLoad
    @PostPersist
    private void markPersisted() {
        newAccount = false;
    }

    protected Account() {
    }

    Account(String email, String passwordHash, Role role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    String email() { return email; }
    String passwordHash() { return passwordHash; }
    Role role() { return role; }
}
