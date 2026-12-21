package com.clinic.web;

import com.clinic.model.AppUser;
import com.clinic.model.Doctor;
import com.clinic.model.Role;
import com.clinic.repo.AppointmentRepository;
import com.clinic.repo.DoctorRepository;
import com.clinic.repo.UserRepository;
import com.clinic.service.UserService;
import com.clinic.web.Dtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Everything under /api/admin is ADMIN-only (enforced by AuthInterceptor). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final DoctorRepository doctors;
    private final AppointmentRepository appointments;
    private final UserRepository users;
    private final UserService userService;

    public AdminController(DoctorRepository doctors, AppointmentRepository appointments,
                           UserRepository users, UserService userService) {
        this.doctors = doctors;
        this.appointments = appointments;
        this.users = users;
        this.userService = userService;
    }

    // ---- doctors ----

    /** Creates the doctor record AND their login (role DOCTOR) together, or neither. */
    @PostMapping("/doctors")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public DoctorView addDoctor(@RequestBody DoctorRequest req) {
        String name = req.name() == null ? "" : req.name().trim();
        String specialty = req.specialty() == null ? "" : req.specialty().trim();
        if (name.isEmpty() || specialty.isEmpty() || name.length() > 100 || specialty.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter the doctor's name and specialty");
        }
        AppUser login = userService.create(name, req.email(), req.password(), Role.DOCTOR);
        return DoctorView.of(doctors.save(new Doctor(name, specialty, login)));
    }

    /** Removes the doctor and their login. Refused if the doctor has any appointments. */
    @DeleteMapping("/doctors/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteDoctor(@PathVariable Long id) {
        Doctor d = doctors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found"));
        if (appointments.existsByDoctorId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This doctor has appointments, so they cannot be removed");
        }
        AppUser login = d.getUser();
        doctors.delete(d);
        if (login != null) {
            doctors.flush();
            users.delete(login);
        }
    }

    // ---- staff accounts ----

    @GetMapping("/staff")
    public List<UserView> staff() {
        return users.findByRoleOrderByName(Role.STAFF).stream().map(UserView::of).toList();
    }

    @PostMapping("/staff")
    @ResponseStatus(HttpStatus.CREATED)
    public UserView addStaff(@RequestBody RegisterRequest req) {
        return UserView.of(userService.create(req.name(), req.email(), req.password(), Role.STAFF));
    }

    @DeleteMapping("/staff/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteStaff(@PathVariable Long id) {
        AppUser u = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Staff account not found"));
        if (u.getRole() != Role.STAFF) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only staff accounts can be removed here");
        }
        users.delete(u);
    }
}
