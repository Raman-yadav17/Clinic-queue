package com.clinic.assistant;

import com.clinic.model.Appointment;
import com.clinic.model.Doctor;
import com.clinic.repo.DoctorRepository;
import com.clinic.service.BookingService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Booking assistant: the model picks tools, this class runs them.
 * The model has NO tool that changes data. It can only propose a slot; the patient books it
 * with the Confirm button, which calls the normal booking endpoint.
 */
@Service
public class AssistantService {

    public record Message(String role, String content) {}
    public record Proposal(Long doctorId, String doctorName, String specialty, LocalDateTime slotStart) {}
    public record Reply(String reply, Proposal proposal) {}

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);
    private static final int MAX_STEPS = 5;
    private static final int MAX_HISTORY = 10;
    private static final int MAX_CHARS = 500;
    private static final int MAX_PER_MINUTE = 6;

    private static final String TOOLS = """
            [
              {"type":"function","function":{"name":"list_doctors",
                "description":"List the clinic's doctors with their id and specialty.",
                "parameters":{"type":"object","properties":{}}}},
              {"type":"function","function":{"name":"find_free_slots",
                "description":"Free appointment times for one doctor on one date.",
                "parameters":{"type":"object","properties":{
                  "doctor_id":{"type":"integer"},
                  "date":{"type":"string","description":"YYYY-MM-DD"}},
                  "required":["doctor_id","date"]}}},
              {"type":"function","function":{"name":"my_appointments",
                "description":"The logged-in patient's own appointments.",
                "parameters":{"type":"object","properties":{}}}},
              {"type":"function","function":{"name":"propose_booking",
                "description":"Show the patient a Confirm button for one free slot. This does not book it.",
                "parameters":{"type":"object","properties":{
                  "doctor_id":{"type":"integer"},
                  "slot_start":{"type":"string","description":"YYYY-MM-DDTHH:MM"}},
                  "required":["doctor_id","slot_start"]}}}
            ]
            """;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<Long, Deque<Long>> recent = new ConcurrentHashMap<>();

    private final BookingService booking;
    private final DoctorRepository doctors;
    private final Clock clock;
    private final String apiKey;
    private final String model;
    private final String url;

    public AssistantService(BookingService booking, DoctorRepository doctors, Clock clock,
                            @Value("${ai.api-key:}") String apiKey,
                            @Value("${ai.model}") String model,
                            @Value("${ai.url:https://api.groq.com/openai/v1/chat/completions}") String url) {
        this.booking = booking;
        this.doctors = doctors;
        this.clock = clock;
        this.apiKey = apiKey;
        this.model = model;
        this.url = url;
    }

    /** patientId always comes from the login token, never from the chat or the model. */
    public Reply chat(Long patientId, List<Message> history) {
        if (apiKey == null || apiKey.isBlank()) {
            throw unavailable("The assistant is not set up. Please book using the form.");
        }
        if (history == null || history.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Type a message first");
        }
        limit(patientId);

        ArrayNode messages = mapper.createArrayNode();
        messages.addObject().put("role", "system").put("content", systemPrompt());
        for (Message m : history.subList(Math.max(0, history.size() - MAX_HISTORY), history.size())) {
            if (m == null || m.content() == null) continue;
            // Only user and assistant turns are accepted from the browser.
            String role = "assistant".equals(m.role()) ? "assistant" : "user";
            String text = m.content().length() > MAX_CHARS ? m.content().substring(0, MAX_CHARS) : m.content();
            messages.addObject().put("role", role).put("content", text);
        }

        Proposal proposal = null;
        try {
            for (int step = 0; step < MAX_STEPS; step++) {
                JsonNode answer = callModel(messages);
                JsonNode calls = answer.path("tool_calls");
                if (!calls.isArray() || calls.isEmpty()) {
                    String text = answer.path("content").asText("").trim();
                    if (text.isEmpty()) break;
                    return new Reply(text, proposal);
                }
                ObjectNode turn = messages.addObject().put("role", "assistant");
                turn.put("content", answer.path("content").asText(""));
                turn.set("tool_calls", calls);

                for (JsonNode call : calls) {
                    String name = call.path("function").path("name").asText();
                    Object result;
                    try {
                        JsonNode args = mapper.readTree(call.path("function").path("arguments").asText("{}"));
                        if ("propose_booking".equals(name)) {
                            proposal = propose(args);
                            result = "Confirm button shown. The slot is NOT booked until the patient presses it.";
                        } else {
                            result = runReadTool(patientId, name, args);
                        }
                    } catch (ResponseStatusException e) {
                        result = Map.of("error", String.valueOf(e.getReason()));
                    } catch (Exception e) {
                        result = Map.of("error", "Invalid tool arguments");
                    }
                    log.info("Assistant tool call: patient={} tool={}", patientId, name);
                    messages.addObject()
                            .put("role", "tool")
                            .put("tool_call_id", call.path("id").asText())
                            .put("content", result instanceof String s ? s : mapper.writeValueAsString(result));
                }
            }
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Assistant failed: {}", e.toString());
            throw unavailable("The assistant is unavailable right now. Please book using the form.");
        }
        if (proposal != null) {
            return new Reply("Press Confirm to book this slot.", proposal);
        }
        throw unavailable("I couldn't work that out. Please try again or use the form.");
    }

    private Object runReadTool(Long patientId, String name, JsonNode args) {
        return switch (name) {
            case "list_doctors" -> doctors.findAll().stream()
                    .map(d -> Map.of("id", d.getId(), "name", d.getName(), "specialty", d.getSpecialty()))
                    .toList();
            case "find_free_slots" -> booking.slots(args.path("doctor_id").asLong(),
                            LocalDate.parse(args.path("date").asText())).stream()
                    .filter(s -> s.available())
                    .map(s -> s.start().toString())
                    .toList();
            case "my_appointments" -> booking.forPatient(patientId).stream()
                    .map(AssistantService::describe)
                    .toList();
            default -> Map.of("error", "Unknown tool");
        };
    }

    private static Map<String, String> describe(Appointment a) {
        return Map.of("doctor", a.getDoctor().getName(),
                "slot_start", a.getSlotStart().toString(),
                "status", a.getStatus().name());
    }

    private Proposal propose(JsonNode args) {
        Long doctorId = args.path("doctor_id").asLong();
        LocalDateTime start = LocalDateTime.parse(args.path("slot_start").asText());
        boolean free = booking.slots(doctorId, start.toLocalDate()).stream()
                .anyMatch(s -> s.available() && s.start().equals(start));
        if (!free) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That slot is not free. Find free slots again.");
        }
        Doctor d = doctors.findById(doctorId).orElseThrow();
        return new Proposal(d.getId(), d.getName(), d.getSpecialty(), start);
    }

    private String systemPrompt() {
        LocalDate today = LocalDate.now(clock);
        return """
                You are the booking assistant of a clinic. Today is %s, %s.
                Use the tools for every fact about doctors, free times and appointments; never guess them.
                You cannot book or cancel anything. When the patient has chosen a time, call propose_booking
                and ask them to press Confirm. Never say an appointment is booked.
                To cancel, tell them to use the Cancel button under My appointments.
                Do not diagnose or give medical advice. If symptoms sound urgent (for example chest pain,
                trouble breathing or heavy bleeding), tell them to get emergency care now.
                Reply briefly in plain text, without markdown.
                """.formatted(today.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH), today);
    }

    private JsonNode callModel(ArrayNode messages) throws Exception {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", model);
        body.put("max_completion_tokens", 1024);
        body.put("reasoning_effort", "low");
        body.put("include_reasoning", false);
        body.set("messages", messages);
        body.set("tools", mapper.readTree(TOOLS));

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("authorization", "Bearer " + apiKey)
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 429) {
            throw unavailable("The assistant is busy. Please wait a minute or use the form.");
        }
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("HTTP " + response.statusCode() + ": " + response.body());
        }
        return mapper.readTree(response.body()).path("choices").path(0).path("message");
    }

    /** Small per-patient limit so one account cannot use up the free AI quota quickly. */
    private void limit(Long patientId) {
        long now = System.currentTimeMillis();
        Deque<Long> times = recent.computeIfAbsent(patientId, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && now - times.peekFirst() > 60_000) times.pollFirst();
            if (times.size() >= MAX_PER_MINUTE) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many messages. Wait a minute.");
            }
            times.addLast(now);
        }
    }

    private static ResponseStatusException unavailable(String message) {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, message);
    }
}
