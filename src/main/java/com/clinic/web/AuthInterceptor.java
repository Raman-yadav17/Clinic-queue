package com.clinic.web;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

import com.clinic.model.AppUser;
import com.clinic.model.Role;
import com.clinic.repo.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Checks the Bearer token on every /api call (except login/register) and enforces roles by path:
 * /api/staff/** needs STAFF, /api/patient/** needs PATIENT.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String USER_ATTR = "user";

    private final TokenStore tokens;
    private final UserRepository users;

    public AuthInterceptor(TokenStore tokens, UserRepository users) {
        this.tokens = tokens;
        this.users = users;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        if ("OPTIONS".equals(req.getMethod())) return true;

        AppUser user = tokens.userId(bearer(req)) == null ? null : users.findById(tokens.userId(bearer(req))).orElse(null);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in");
        }

        String path = req.getRequestURI();
        if (path.startsWith("/api/admin/") && user.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin only");
        }
        if (path.startsWith("/api/staff/") && user.getRole() != Role.STAFF && user.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Staff only");
        }
        if (path.startsWith("/api/doctor/") && user.getRole() != Role.DOCTOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Doctors only");
        }
        if (path.startsWith("/api/patient/") && user.getRole() != Role.PATIENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Patients only");
        }
        req.setAttribute(USER_ATTR, user);
        return true;
    }

    public static String bearer(HttpServletRequest req) {
        String h = req.getHeader("Authorization");
        return (h != null && h.startsWith("Bearer ")) ? h.substring(7) : null;
    }
}