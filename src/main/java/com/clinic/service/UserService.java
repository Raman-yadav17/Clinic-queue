package com.clinic.service;

import com.clinic.model.AppUser;
import com.clinic.model.Role;
import com.clinic.repo.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** One place that creates accounts, so validation is identical for sign-up, staff and admin. */
@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder encoder;

    public UserService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    public AppUser create(String name, String email, String password, Role role) {
        String n = name == null ? "" : name.trim();
        String e = email == null ? "" : email.trim().toLowerCase();
        if (n.isEmpty() || n.length() > 100 || !e.contains("@") || e.length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a name and a valid email");
        }
        if (password == null || password.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters");
        }
        if (users.findByEmail(e).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That email is already registered");
        }
        try {
            return users.save(new AppUser(n, e, encoder.encode(password), role));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That email is already registered");
        }
    }
}
