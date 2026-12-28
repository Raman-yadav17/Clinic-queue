package com.clinic;

import com.clinic.model.AppUser;
import com.clinic.model.Doctor;
import com.clinic.model.Role;
import com.clinic.repo.AppointmentRepository;
import com.clinic.repo.DoctorRepository;
import com.clinic.repo.UserRepository;
import com.clinic.assistant.AssistantService;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Uses a fake AI server and an in-memory database: no API key or MySQL needed. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:assistant;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "clinic.seed-demo=false",
        "ai.api-key=test-key"
})
class AssistantTest {

    static final Deque<String> replies = new ArrayDeque<>();
    static final HttpServer fake = start();

    static HttpServer start() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            s.createContext("/", x -> {
                x.getRequestBody().readAllBytes();
                byte[] out = replies.remove().getBytes();
                x.sendResponseHeaders(200, out.length);
                x.getResponseBody().write(out);
                x.close();
            });
            s.start();
            return s;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void url(DynamicPropertyRegistry r) {
        r.add("ai.url", () -> "http://127.0.0.1:" + fake.getAddress().getPort() + "/");
    }

    @AfterAll
    static void stop() {
        fake.stop(0);
    }

    @Autowired AssistantService assistant;
    @Autowired DoctorRepository doctors;
    @Autowired UserRepository users;
    @Autowired AppointmentRepository appointments;

    @Test
    void proposesAFreeSlotButNeverBooksIt() {
        AppUser patient = users.save(new AppUser("Test", "t@example.com", "x", Role.PATIENT));
        Doctor doctor = doctors.save(new Doctor("Dr Test", "General"));
        String slot = LocalDate.now().plusDays(2) + "T10:00";

        replies.add("""
                {"choices":[{"message":{"content":null,"tool_calls":[{"id":"c1","type":"function","function":
                {"name":"propose_booking","arguments":"{\\"doctor_id\\":%d,\\"slot_start\\":\\"%s\\"}"}}]}}]}
                """.formatted(doctor.getId(), slot));
        replies.add("{\"choices\":[{\"message\":{\"content\":\"Press Confirm.\"}}]}");

        AssistantService.Reply reply = assistant.chat(patient.getId(),
                List.of(new AssistantService.Message("user", "book me")));

        assertNotNull(reply.proposal());
        assertEquals(doctor.getId(), reply.proposal().doctorId());
        assertEquals("Press Confirm.", reply.reply());
        assertEquals(0, appointments.count());
    }
}
