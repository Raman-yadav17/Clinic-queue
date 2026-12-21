package com.clinic.service;

import com.clinic.model.*;
import com.clinic.repo.*;
import com.clinic.web.Dtos.NoteView;
import com.clinic.web.Dtos.PatientDetail;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class PatientService {

    private final UserRepository users;
    private final PatientNoteRepository notes;
    private final AiSummaryService ai;
    private final Clock clock;

    public PatientService(UserRepository users, PatientNoteRepository notes, AiSummaryService ai, Clock clock) {
        this.users = users;
        this.notes = notes;
        this.ai = ai;
        this.clock = clock;
    }

    public PatientDetail detail(Long patientId) {
        AppUser p = patient(patientId);
        return toDetail(p, notes.findByPatientIdOrderByCreatedAtDesc(patientId));
    }

    /** Saves the note first (so it is never lost), then refreshes the summary. */
    public PatientDetail addNote(Long patientId, String text) {
        if (text == null || text.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Note cannot be empty");
        }
        if (text.length() > 4000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Note is too long (max 4000 characters)");
        }
        AppUser p = patient(patientId);
        notes.save(new PatientNote(p, text.trim(), LocalDateTime.now(clock)));
        return resummarise(p);
    }

    public PatientDetail resummarise(Long patientId) {
        return resummarise(patient(patientId));
    }

    private PatientDetail resummarise(AppUser p) {
        List<PatientNote> all = notes.findByPatientIdOrderByCreatedAtDesc(p.getId());
        AiSummaryService.Summary s = ai.summarise(all);
        p.setSummary(s.text(), s.source());
        users.save(p);
        return toDetail(p, all);
    }

    private AppUser patient(Long id) {
        AppUser p = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found"));
        if (p.getRole() != Role.PATIENT) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found");
        }
        return p;
    }

    private PatientDetail toDetail(AppUser p, List<PatientNote> all) {
        return new PatientDetail(p.getId(), p.getName(), p.getSummary(), p.getSummarySource(),
                all.stream().map(NoteView::of).toList());
    }
}
