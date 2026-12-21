package com.clinic.model;

import jakarta.persistence.*;

@Entity
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String specialty;

    /** The doctor's login account (role DOCTOR). Null for doctors without a login. */
    @OneToOne
    @JoinColumn(name = "user_id", unique = true)
    private AppUser user;

    protected Doctor() {}

    public Doctor(String name, String specialty) {
        this(name, specialty, null);
    }

    public Doctor(String name, String specialty, AppUser user) {
        this.name = name;
        this.specialty = specialty;
        this.user = user;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getSpecialty() { return specialty; }
    public AppUser getUser() { return user; }
}
