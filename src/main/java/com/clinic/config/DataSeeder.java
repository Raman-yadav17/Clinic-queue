package com.clinic.config;

import com.clinic.model.*;
import com.clinic.repo.*;
import com.clinic.service.AiSummaryService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Demo data so the app never looks empty. Runs only on an EMPTY database.
 * All names, notes and medicines are made up for demonstration.
 *
 * Login for every patient: <name>@demo.com / demo123   (e.g. asha@demo.com)
 * Staff login: staff@clinic.com / staff123      Admin login: admin@clinic.com / admin123
 * Doctor logins: meera@clinic.com, arjun@clinic.com, sana@clinic.com, rohan@clinic.com / doctor123
 *
 * Turned off on a real deployment with SEED_DEMO=false (the demo passwords are public).
 */
@Component
@Order(1)
@ConditionalOnProperty(name = "clinic.seed-demo", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements CommandLineRunner {

    private final UserRepository users;
    private final DoctorRepository doctors;
    private final AppointmentRepository appointments;
    private final PatientNoteRepository notes;
    private final AiSummaryService ai;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public DataSeeder(UserRepository users, DoctorRepository doctors, AppointmentRepository appointments,
                      PatientNoteRepository notes, AiSummaryService ai, PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.doctors = doctors;
        this.appointments = appointments;
        this.notes = notes;
        this.ai = ai;
        this.encoder = encoder;
        this.clock = clock;
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) return;

        // ---- admin and staff ----
        users.save(new AppUser("Clinic Admin", "admin@clinic.com", encoder.encode("admin123"), Role.ADMIN));
        users.save(new AppUser("Front Desk", "staff@clinic.com", encoder.encode("staff123"), Role.STAFF));

        // ---- doctors (keep Dr. Meera first: the concurrency test uses the first doctor) ----
        Doctor meera = doctor("Dr. Meera Iyer", "General Physician", "meera@clinic.com");
        Doctor arjun = doctor("Dr. Arjun Rao", "Cardiologist", "arjun@clinic.com");
        Doctor sana = doctor("Dr. Sana Khan", "Dermatologist", "sana@clinic.com");
        Doctor rohan = doctor("Dr. Rohan Das", "Orthopedic Surgeon", "rohan@clinic.com");

        // ---- patients ----
        AppUser asha = patient("Asha Verma", "asha@demo.com");
        AppUser ravi = patient("Ravi Kumar", "ravi@demo.com");
        AppUser priya = patient("Priya Nair", "priya@demo.com");
        AppUser irfan = patient("Mohammed Irfan", "irfan@demo.com");
        AppUser sneha = patient("Sneha Patil", "sneha@demo.com");
        AppUser karan = patient("Karan Mehta", "karan@demo.com");
        AppUser lakshmi = patient("Lakshmi Reddy", "lakshmi@demo.com");
        AppUser vikram = patient("Vikram Singh", "vikram@demo.com"); // new patient: no notes yet
        List<AppUser> allPatients = List.of(asha, ravi, priya, irfan, sneha, karan, lakshmi, vikram);

        // ---- today's queue (a mix of statuses so the staff screen looks alive) ----
        appt(meera, karan, 0, 9, 0, AppointmentStatus.DONE);
        appt(meera, lakshmi, 0, 9, 30, AppointmentStatus.DONE);
        appt(meera, asha, 0, 10, 0, AppointmentStatus.IN_CONSULTATION);
        appt(meera, ravi, 0, 10, 30, AppointmentStatus.WAITING);
        appt(meera, vikram, 0, 11, 0, AppointmentStatus.BOOKED);

        appt(arjun, priya, 0, 9, 30, AppointmentStatus.DONE);
        appt(arjun, irfan, 0, 10, 0, AppointmentStatus.WAITING);
        appt(arjun, sneha, 0, 11, 30, AppointmentStatus.BOOKED);

        appt(sana, sneha, 0, 10, 0, AppointmentStatus.WAITING);
        appt(sana, priya, 0, 15, 0, AppointmentStatus.BOOKED);

        appt(rohan, irfan, 0, 14, 30, AppointmentStatus.BOOKED);

        // ---- upcoming days ----
        appt(meera, priya, 1, 9, 30, AppointmentStatus.BOOKED);
        appt(arjun, lakshmi, 1, 10, 0, AppointmentStatus.BOOKED);
        appt(sana, karan, 1, 11, 0, AppointmentStatus.BOOKED);
        appt(arjun, asha, 2, 12, 0, AppointmentStatus.BOOKED);

        // ---- visit notes (fictional) ----
        note(asha, 60, "Visit 1: Came in with recurring headaches for 3 weeks, mostly evenings. BP 150/95. No prior history of "
                + "hypertension. Advised to track BP at home and reduce salt. Started Amlodipine 5mg once daily.");
        note(asha, 30, "Visit 2: Headaches reduced to once a week. Home BP readings averaging 138/88. Mild ankle swelling "
                + "reported, likely from Amlodipine. Continue same dose, recheck in a month.");
        note(asha, 2, "Visit 3: Swelling settled. BP 128/82. Patient also mentions poor sleep and stress at work. "
                + "Discussed sleep hygiene. Follow-up in 3 months with fasting blood sugar and lipid profile.");

        note(ravi, 90, "Visit 1: Fatigue and increased thirst for two months. Fasting sugar 142 mg/dL, HbA1c 7.1%. "
                + "Advised diet changes and daily 30 minute walk. Started Metformin 500mg twice daily.");
        note(ravi, 40, "Visit 2: Energy improved. Fasting sugar 118. Mild stomach upset in the first week, now resolved. "
                + "Continue Metformin. Repeat HbA1c in 3 months.");

        note(priya, 75, "Visit 1: Throbbing headaches on one side with light sensitivity, 2 to 3 times a month. "
                + "Triggers noted: skipped meals, late nights. Advised regular meals and headache diary. Paracetamol as needed.");
        note(priya, 20, "Visit 2: Diary shows 2 episodes this month, both after missed meals. Added magnesium supplement. "
                + "Review in 6 weeks; consider preventive medicine if frequency increases.");

        note(irfan, 50, "Visit 1: Right knee pain for 6 weeks after football, worse on stairs. No swelling. "
                + "Advised rest, ice, knee brace and physiotherapy exercises. Ibuprofen 400mg after food for 5 days.");
        note(irfan, 14, "Visit 2: Pain reduced by half. Physio ongoing. Mild clicking on bending. "
                + "X-ray advised to rule out cartilage injury. Avoid running until review.");

        note(sneha, 45, "Visit 1: Itchy dry patches on both elbows and behind knees for 2 months, worse in winter. "
                + "Diagnosed as eczema. Prescribed moisturiser twice daily and mild steroid cream for flare-ups.");
        note(sneha, 10, "Visit 2: Patches much better. One small flare near left elbow, settled with the cream. "
                + "Advised fragrance-free soap and cotton clothing. Follow-up only if it worsens.");

        note(karan, 25, "Visit 1: Sore throat and mild fever for 3 days. Throat red, no pus. Likely viral. "
                + "Advised rest, warm fluids and paracetamol. Return if fever lasts beyond 5 days.");

        note(lakshmi, 35, "Visit 1: Occasional chest tightness while climbing stairs for a month. ECG normal in clinic. "
                + "Referred to cardiology for stress test. Advised to avoid heavy exertion until review.");
        note(lakshmi, 8, "Visit 2: Stress test arranged for next week. No episodes at rest. "
                + "Continue to avoid heavy exertion. Bring test report to the cardiology appointment.");

        // ---- summaries (AI if ANTHROPIC_API_KEY is set, otherwise basic offline summary) ----
        for (AppUser p : allPatients) {
            AiSummaryService.Summary s = ai.summarise(notes.findByPatientIdOrderByCreatedAtDesc(p.getId()));
            AppUser fresh = users.findById(p.getId()).orElseThrow();
            fresh.setSummary(s.text(), s.source());
            users.save(fresh);
        }
    }

    // ---------------------------------------------------------------- helpers

    /** A doctor record plus their DOCTOR login (password doctor123). */
    private Doctor doctor(String name, String specialty, String email) {
        AppUser login = users.save(new AppUser(name, email, encoder.encode("doctor123"), Role.DOCTOR));
        return doctors.save(new Doctor(name, specialty, login));
    }

    private AppUser patient(String name, String email) {
        return users.save(new AppUser(name, email, encoder.encode("demo123"), Role.PATIENT));
    }

    /** dayOffset 0 = today, 1 = tomorrow ... Times must sit on the 30-minute grid. */
    private void appt(Doctor doctor, AppUser patient, int dayOffset, int hour, int minute, AppointmentStatus status) {
        LocalDateTime start = LocalDate.now(clock).plusDays(dayOffset).atTime(hour, minute);
        Appointment a = new Appointment(doctor, patient, start);
        a.setStatus(status);
        appointments.save(a);
    }

    private void note(AppUser patient, int daysAgo, String text) {
        notes.save(new PatientNote(patient, text, LocalDateTime.now(clock).minusDays(daysAgo)));
    }
}
