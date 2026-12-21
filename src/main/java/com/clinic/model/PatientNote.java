package com.clinic.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class PatientNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "patient_id")
    private AppUser patient;

    @Column(nullable = false, length = 4000)
    private String content;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected PatientNote() {}

    public PatientNote(AppUser patient, String content, LocalDateTime createdAt) {
        this.patient = patient;
        this.content = content;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public AppUser getPatient() { return patient; }
    public String getContent() { return content; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
