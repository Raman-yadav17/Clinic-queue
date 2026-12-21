package com.clinic.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * THE double-booking guard lives here: the unique constraint on (doctor_id, slot_start).
 * Even if two requests race past the application-level check, the database rejects the second insert.
 */
@Entity
@Table(
    name = "appointment",
    uniqueConstraints = @UniqueConstraint(name = "uq_doctor_slot", columnNames = {"doctor_id", "slot_start"})
)
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "doctor_id")
    private Doctor doctor;

    @ManyToOne(optional = false)
    @JoinColumn(name = "patient_id")
    private AppUser patient;

    @Column(name = "slot_start", nullable = false)
    private LocalDateTime slotStart;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AppointmentStatus status = AppointmentStatus.BOOKED;

    protected Appointment() {}

    public Appointment(Doctor doctor, AppUser patient, LocalDateTime slotStart) {
        this.doctor = doctor;
        this.patient = patient;
        this.slotStart = slotStart;
    }

    public Long getId() { return id; }
    public Doctor getDoctor() { return doctor; }
    public AppUser getPatient() { return patient; }
    public LocalDateTime getSlotStart() { return slotStart; }
    public AppointmentStatus getStatus() { return status; }
    public void setStatus(AppointmentStatus status) { this.status = status; }
}
