package com.clinic.web;

import com.clinic.model.Role;
import com.clinic.service.BookingService;
import com.clinic.service.PatientService;
import com.clinic.service.UserService;
import com.clinic.web.Dtos.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Everything under /api/staff is for STAFF (and ADMIN), enforced by AuthInterceptor. */
@RestController
@RequestMapping("/api/staff")
public class StaffController {

    private final BookingService booking;
    private final PatientService patients;
    private final UserService userService;

    public StaffController(BookingService booking, PatientService patients, UserService userService) {
        this.booking = booking;
        this.patients = patients;
        this.userService = userService;
    }

    @GetMapping("/queue")
    public List<AppointmentView> queue(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return booking.queue(date != null ? date : booking.today()).stream().map(AppointmentView::of).toList();
    }

    @PatchMapping("/appointments/{id}/status")
    public AppointmentView setStatus(@PathVariable Long id, @RequestBody StatusRequest req) {
        return AppointmentView.of(booking.updateStatus(id, req.status()));
    }

    /** Front desk registers a walk-in patient with a temporary password to hand over. */
    @PostMapping("/patients")
    @ResponseStatus(HttpStatus.CREATED)
    public UserView registerPatient(@RequestBody RegisterRequest req) {
        return UserView.of(userService.create(req.name(), req.email(), req.password(), Role.PATIENT));
    }

    @GetMapping("/patients/{id}")
    public PatientDetail patient(@PathVariable Long id) {
        return patients.detail(id);
    }

    @PostMapping("/patients/{id}/notes")
    public PatientDetail addNote(@PathVariable Long id, @RequestBody NoteRequest req) {
        return patients.addNote(id, req.text());
    }

    @PostMapping("/patients/{id}/summarize")
    public PatientDetail summarize(@PathVariable Long id) {
        return patients.resummarise(id);
    }
}
