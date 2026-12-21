package com.clinic.service;

import com.clinic.model.PatientNote;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Summarises a patient's notes. Uses the Anthropic Messages API when ANTHROPIC_API_KEY is set,
 * otherwise (or on any failure) falls back to a basic offline summary so the demo never breaks.
 * Privacy: only the note text is sent - never the patient's name or email.
 */
@Service
public class AiSummaryService {

    public record Summary(String text, String source) {}

    private static final Logger log = LoggerFactory.getLogger(AiSummaryService.class);
    private static final String SYSTEM_PROMPT = """
            You summarise clinic notes for a busy doctor. Reply with exactly 3 short bullet points
            (start each with "- "): 1) key conditions or complaints, 2) medications or treatments mentioned,
            3) most recent visit outcome or what needs follow-up. Only use facts present in the notes.
            Never invent diagnoses. If something is not mentioned, write "not recorded".
            """;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String apiKey;
    private final String model;

    public AiSummaryService(@Value("${ai.api-key:}") String apiKey, @Value("${ai.model}") String model) {
        this.apiKey = apiKey;
        this.model = model;
    }

    /** Notes are expected newest-first. */
    public Summary summarise(List<PatientNote> notesNewestFirst) {
        if (notesNewestFirst.isEmpty()) {
            return new Summary("No notes yet.", "BASIC");
        }
        if (apiKey == null || apiKey.isBlank()) {
            return basic(notesNewestFirst);
        }
        try {
            return new Summary(callModel(notesNewestFirst), "AI");
        } catch (Exception e) {
            log.warn("AI summary failed, using basic summary: {}", e.toString());
            return basic(notesNewestFirst);
        }
    }

    private String callModel(List<PatientNote> notesNewestFirst) throws Exception {
        StringBuilder sb = new StringBuilder();
        // oldest first reads more naturally for the model
        for (int i = notesNewestFirst.size() - 1; i >= 0; i--) {
            PatientNote n = notesNewestFirst.get(i);
            sb.append("[").append(n.getCreatedAt().toLocalDate()).append("] ").append(n.getContent()).append("\n");
        }
        String body = mapper.writeValueAsString(Map.of(
                "model", model,
                "max_tokens", 300,
                "system", SYSTEM_PROMPT,
                "messages", List.of(Map.of("role", "user", "content", sb.toString()))));

        HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages"))
                .timeout(Duration.ofSeconds(20))
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("HTTP " + response.statusCode() + ": " + response.body());
        }
        JsonNode text = mapper.readTree(response.body()).path("content").path(0).path("text");
        if (text.isMissingNode() || text.asText().isBlank()) {
            throw new IllegalStateException("Empty response from model");
        }
        return text.asText().trim();
    }

    /** Offline fallback: first sentence of the three most recent notes. */
    private Summary basic(List<PatientNote> notesNewestFirst) {
        StringBuilder sb = new StringBuilder();
        notesNewestFirst.stream().limit(3).forEach(n -> {
            String c = n.getContent().trim().replaceAll("\\s+", " ");
            int dot = c.indexOf(". ");
            String first = dot > 0 ? c.substring(0, dot + 1) : c;
            if (first.length() > 160) first = first.substring(0, 157) + "...";
            sb.append("- ").append(n.getCreatedAt().toLocalDate()).append(": ").append(first).append("\n");
        });
        return new Summary(sb.toString().trim(), "BASIC");
    }
}
