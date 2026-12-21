package com.clinic.web;

import com.clinic.model.AppUser;
import com.clinic.repo.DoctorRepository;
import com.clinic.service.BookingService;
import com.clinic.web.Dtos.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class PatientController {

    private final BookingService booking;
    private final DoctorRepository doctors;

    public PatientController(BookingService booking, DoctorRepository doctors) {
        this.booking = booking;
        this.doctors = doctors;
    }

    // ---- any logged-in user ----

    @GetMapping("/doctors")
    public List<DoctorView> doctors() {
        return doctors.findAll().stream().map(DoctorView::of).toList();
    }

    @GetMapping("/doctors/{id}/slots")
    public List<SlotView> slots(@PathVariable Long id,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return booking.slots(id, date);
    }

    // ---- patients only (enforced by AuthInterceptor) ----

    @PostMapping("/patient/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentView book(@RequestAttribute(AuthInterceptor.USER_ATTR) AppUser me, @RequestBody BookRequest req) {
        return AppointmentView.of(booking.book(me.getId(), req.doctorId(), req.slotStart()));
    }

    @GetMapping("/patient/appointments")
    public List<AppointmentView> mine(@RequestAttribute(AuthInterceptor.USER_ATTR) AppUser me) {
        return booking.forPatient(me.getId()).stream().map(AppointmentView::of).toList();
    }

    @DeleteMapping("/patient/appointments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@RequestAttribute(AuthInterceptor.USER_ATTR) AppUser me, @PathVariable Long id) {
        booking.cancel(me.getId(), id);
    }
}
