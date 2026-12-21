package com.clinic.service;

import com.clinic.model.*;
import com.clinic.repo.*;
import com.clinic.web.Dtos.SlotView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class BookingService {

    private final AppointmentRepository appointments;
    private final DoctorRepository doctors;
    private final UserRepository users;
    private final Clock clock;
    private final int startHour;
    private final int endHour;
    private final int slotMinutes;

    public BookingService(AppointmentRepository appointments, DoctorRepository doctors, UserRepository users,
                          Clock clock,
                          @Value("${clinic.start-hour}") int startHour,
                          @Value("${clinic.end-hour}") int endHour,
                          @Value("${clinic.slot-minutes}") int slotMinutes) {
        this.appointments = appointments;
        this.doctors = doctors;
        this.users = users;
        this.clock = clock;
        this.startHour = startHour;
        this.endHour = endHour;
        this.slotMinutes = slotMinutes;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /** All slots for a doctor on a date, each flagged available or not. */
    public List<SlotView> slots(Long doctorId, LocalDate date) {
        if (!doctors.existsById(doctorId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found");
        }
        Set<LocalDateTime> taken = new HashSet<>();
        appointments.findByDoctorIdAndSlotStartBetween(doctorId, date.atStartOfDay(), date.plusDays(1).atStartOfDay())
                .forEach(a -> taken.add(a.getSlotStart()));

        LocalDateTime now = LocalDateTime.now(clock);
        List<SlotView> result = new ArrayList<>();
        LocalDateTime end = date.atTime(endHour, 0);
        for (LocalDateTime t = date.atTime(startHour, 0); t.isBefore(end); t = t.plusMinutes(slotMinutes)) {
            result.add(new SlotView(t, !taken.contains(t) && t.isAfter(now)));
        }
        return result;
    }

    /**
     * Book a slot. The pre-check gives a friendly message in the normal case;
     * the DB unique constraint is the real guarantee when two requests race.
     */
    public Appointment book(Long patientId, Long doctorId, LocalDateTime slotStart) {
        if (doctorId == null || slotStart == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Doctor and slot are required");
        }
        if (!isValidSlot(slotStart)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That is not a valid slot");
        }
        if (!slotStart.isAfter(LocalDateTime.now(clock))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That slot is in the past");
        }
        Doctor doctor = doctors.findById(doctorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Doctor not found"));
        AppUser patient = users.findById(patientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please log in again"));

        if (appointments.existsByDoctorIdAndSlotStart(doctorId, slotStart)) {
            throw slotTaken();
        }
        try {
            return appointments.saveAndFlush(new Appointment(doctor, patient, slotStart));
        } catch (DataIntegrityViolationException e) {
            // Lost the race: another request inserted the same (doctor, slot) first.
            throw slotTaken();
        }
    }

    public List<Appointment> forPatient(Long patientId) {
        return appointments.findByPatientIdOrderBySlotStartDesc(patientId);
    }

    public List<Appointment> queue(LocalDate date) {
        return appointments.findBySlotStartBetweenOrderBySlotStart(date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }

    public List<Appointment> queueForDoctor(Long doctorId, LocalDate date) {
        return appointments.findByDoctorIdAndSlotStartBetweenOrderBySlotStart(
                doctorId, date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }

    /** A doctor may only change the status of their own appointments. */
    public Appointment updateStatusAsDoctor(Long doctorId, Long appointmentId, AppointmentStatus status) {
        Appointment a = appointments.findById(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
        if (!a.getDoctor().getId().equals(doctorId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your appointment");
        }
        return updateStatus(appointmentId, status);
    }

    /** Cancelling deletes the row, which frees the slot for someone else. */
    public void cancel(Long patientId, Long appointmentId) {
        Appointment a = appointments.findById(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
        if (!a.getPatient().getId().equals(patientId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your appointment");
        }
        if (a.getStatus() != AppointmentStatus.BOOKED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Too late to cancel - the visit has started");
        }
        appointments.delete(a);
    }

    public Appointment updateStatus(Long appointmentId, AppointmentStatus status) {
        if (status == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status is required");
        }
        Appointment a = appointments.findById(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found"));
        a.setStatus(status);
        return appointments.save(a);
    }

    private boolean isValidSlot(LocalDateTime t) {
        if (t.getSecond() != 0 || t.getNano() != 0) return false;
        int minutesIntoDay = t.getHour() * 60 + t.getMinute();
        int open = startHour * 60;
        int close = endHour * 60;
        return minutesIntoDay >= open && minutesIntoDay < close && (minutesIntoDay - open) % slotMinutes == 0;
    }

    private ResponseStatusException slotTaken() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Sorry, that slot was just taken. Please pick another.");
    }
}
