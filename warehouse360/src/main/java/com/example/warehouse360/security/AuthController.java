package com.example.warehouse360.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    private final AccountService accounts;

    AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/csrf")
    CsrfResponse csrf(CsrfToken csrf) {
        return new CsrfResponse(csrf.getHeaderName(), csrf.getToken());
    }

    @GetMapping("/me")
    SessionUser me(Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
        return new SessionUser(authentication.getName(), admin ? Account.Role.ADMIN : Account.Role.STAFF);
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    void signup(@Valid @RequestBody Signup input) {
        accounts.registerStaff(input.email(), input.password());
    }

    record Signup(@NotBlank @Email @Size(max = 254) String email,
                  @NotBlank @Size(min = 12, max = 72) String password) {}
    record SessionUser(String email, Account.Role role) {}
    record CsrfResponse(String headerName, String token) {}
}
