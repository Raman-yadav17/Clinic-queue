package com.clinic.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.clinic.model.PatientNote;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Summarises a patient's notes. Uses the Groq chat completions API when GROQ_API_KEY is set,
 * otherwise (or on any failure) falls back to a basic offline summary so the demo never breaks.
 * Privacy: the patient's name and email fields are not sent, but the note text is sent as written.
 */
@Service
public class AiSummaryService {

    public record Summary(String text, String source) {}

    private static final Logger log = LoggerFactory.getLogger(AiSummaryService.class);
    private static final String API_URL = "https://api.groq.com/openai/v1/chat/completions";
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
                // gpt-oss models spend part of this budget on reasoning, so leave headroom
                "max_completion_tokens", 1024,
                "reasoning_effort", "low",
                "include_reasoning", false,
                "messages", List.of(
                        Map.of("role", "system", "content", SYSTEM_PROMPT),
                        Map.of("role", "user", "content", sb.toString()))));

        HttpRequest request = HttpRequest.newBuilder(URI.create(API_URL))
                .timeout(Duration.ofSeconds(20))
                .header("authorization", "Bearer " + apiKey)
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("HTTP " + response.statusCode() + ": " + response.body());
        }
        JsonNode text = mapper.readTree(response.body()).path("choices").path(0).path("message").path("content");
        if (!text.isTextual() || text.asText().isBlank()) {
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
