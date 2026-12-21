package com.clinic.model;

import jakarta.persistence.*;

@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    /** AI (or fallback) summary of this patient's notes. */
    @Column(length = 2000)
    private String summary;

    /** "AI" or "BASIC" - so the UI never passes off a fallback as AI. */
    private String summarySource;

    protected AppUser() {}

    public AppUser(String name, String email, String passwordHash, Role role) {
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public String getSummary() { return summary; }
    public String getSummarySource() { return summarySource; }

    public void setSummary(String summary, String source) {
        this.summary = summary;
        this.summarySource = source;
    }
}
