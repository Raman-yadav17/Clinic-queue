package com.clinic.web;

import com.clinic.model.AppUser;
import com.clinic.model.Doctor;
import com.clinic.repo.AppointmentRepository;
import com.clinic.repo.DoctorRepository;
import com.clinic.service.BookingService;
import com.clinic.service.PatientService;
import com.clinic.web.Dtos.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/**
 * Everything under /api/doctor is DOCTOR-only (enforced by AuthInterceptor).
 * A doctor sees only their own queue, and only patients who have an appointment with them.
 */
@RestController
@RequestMapping("/api/doctor")
public class DoctorController {

    private final BookingService booking;
    private final PatientService patients;
    private final DoctorRepository doctors;
    private final AppointmentRepository appointments;

    public DoctorController(BookingService booking, PatientService patients,
                            DoctorRepository doctors, AppointmentRepository appointments) {
        this.booking = booking;
        this.patients = patients;
        this.doctors = doctors;
        this.appointments = appointments;
    }

    @GetMapping("/queue")
    public List<AppointmentView> queue(@RequestAttribute(AuthInterceptor.USER_ATTR) AppUser me,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Doctor d = doctorFor(me);
        return booking.queueForDoctor(d.getId(), date != null ? date : booking.today())
                .stream().map(AppointmentView::of).toList();
    }

    @PatchMapping("/appointments/{id}/status")
    public AppointmentView setStatus(@RequestAttribute(AuthInterceptor.USER_ATTR) AppUser me,
                                     @PathVariable Long id, @RequestBody StatusRequest req) {
        Doctor d = doctorFor(me);
        return AppointmentView.of(booking.updateStatusAsDoctor(d.getId(), id, req.status()));
    }

    @GetMapping("/patients/{id}")
    public PatientDetail patient(@RequestAttribute(AuthInterceptor.USER_ATTR) AppUser me, @PathVariable Long id) {
        requireMyPatient(me, id);
        return patients.detail(id);
    }

    @PostMapping("/patients/{id}/notes")
    public PatientDetail addNote(@RequestAttribute(AuthInterceptor.USER_ATTR) AppUser me,
                                 @PathVariable Long id, @RequestBody NoteRequest req) {
        requireMyPatient(me, id);
        return patients.addNote(id, req.text());
    }

    private Doctor doctorFor(AppUser me) {
        return doctors.findByUserId(me.getId()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "No doctor profile is linked to this account"));
    }

    private void requireMyPatient(AppUser me, Long patientId) {
        Doctor d = doctorFor(me);
        if (!appointments.existsByDoctorIdAndPatientId(d.getId(), patientId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This patient has no appointment with you");
        }
    }
}
