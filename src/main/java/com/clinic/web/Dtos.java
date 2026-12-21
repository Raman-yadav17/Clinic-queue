package com.clinic.web;

import com.clinic.model.*;

import java.time.LocalDateTime;
import java.util.List;

/** Request/response shapes. Entities are never sent to the browser directly. */
public final class Dtos {
    private Dtos() {}

    // ---- requests ----
    public record LoginRequest(String email, String password) {}
    public record RegisterRequest(String name, String email, String password) {}
    public record BookRequest(Long doctorId, LocalDateTime slotStart) {}
    public record NoteRequest(String text) {}
    public record StatusRequest(AppointmentStatus status) {}
    public record DoctorRequest(String name, String specialty, String email, String password) {}

    // ---- responses ----
    public record SessionView(String token, String name, Role role) {}

    public record UserView(Long id, String name, String email, Role role) {
        public static UserView of(AppUser u) {
            return new UserView(u.getId(), u.getName(), u.getEmail(), u.getRole());
        }
    }

    public record DoctorView(Long id, String name, String specialty) {
        public static DoctorView of(Doctor d) {
            return new DoctorView(d.getId(), d.getName(), d.getSpecialty());
        }
    }

    public record SlotView(LocalDateTime start, boolean available) {}

    public record AppointmentView(Long id, Long patientId, String patientName,
                                  String doctorName, String specialty,
                                  LocalDateTime slotStart, AppointmentStatus status) {
        public static AppointmentView of(Appointment a) {
            return new AppointmentView(a.getId(), a.getPatient().getId(), a.getPatient().getName(),
                    a.getDoctor().getName(), a.getDoctor().getSpecialty(),
                    a.getSlotStart(), a.getStatus());
        }
    }

    public record NoteView(Long id, String content, LocalDateTime createdAt) {
        public static NoteView of(PatientNote n) {
            return new NoteView(n.getId(), n.getContent(), n.getCreatedAt());
        }
    }

    public record PatientDetail(Long id, String name, String summary, String summarySource, List<NoteView> notes) {}
}
