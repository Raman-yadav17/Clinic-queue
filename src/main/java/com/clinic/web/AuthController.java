package com.clinic.web;

import com.clinic.model.AppUser;
import com.clinic.model.Role;
import com.clinic.repo.UserRepository;
import com.clinic.service.UserService;
import com.clinic.web.Dtos.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final TokenStore tokens;
    private final UserService userService;

    public AuthController(UserRepository users, PasswordEncoder encoder, TokenStore tokens, UserService userService) {
        this.users = users;
        this.encoder = encoder;
        this.tokens = tokens;
        this.userService = userService;
    }

    @PostMapping("/login")
    public SessionView login(@RequestBody LoginRequest req) {
        AppUser u = req.email() == null ? null : users.findByEmail(req.email().trim().toLowerCase()).orElse(null);
        if (u == null || req.password() == null || !encoder.matches(req.password(), u.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password");
        }
        return new SessionView(tokens.issue(u.getId()), u.getName(), u.getRole());
    }

    /**
     * Public sign-up always creates a PATIENT. Staff accounts are created by an admin,
     * and the first admin comes from ADMIN_EMAIL / ADMIN_PASSWORD at startup.
     */
    @PostMapping("/register")
    public SessionView register(@RequestBody RegisterRequest req) {
        AppUser u = userService.create(req.name(), req.email(), req.password(), Role.PATIENT);
        return new SessionView(tokens.issue(u.getId()), u.getName(), u.getRole());
    }

    @PostMapping("/logout")
    public void logout(HttpServletRequest request) {
        tokens.revoke(AuthInterceptor.bearer(request));
    }
}
