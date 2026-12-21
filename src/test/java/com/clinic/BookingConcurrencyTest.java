package com.clinic;

import com.clinic.repo.AppointmentRepository;
import com.clinic.repo.DoctorRepository;
import com.clinic.repo.UserRepository;
import com.clinic.service.BookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Proof for the demo: many people grab the same slot at once, exactly one wins. */
@SpringBootTest
class BookingConcurrencyTest {

    @Autowired BookingService booking;
    @Autowired UserRepository users;
    @Autowired DoctorRepository doctors;
    @Autowired AppointmentRepository appointments;
    @Autowired Clock clock;

    @Test
    void onlyOneOfManyConcurrentBookingsWins() throws Exception {
        Long doctorId = doctors.findAll().get(0).getId();
        Long patientId = users.findByEmail("asha@demo.com").orElseThrow().getId();
        LocalDateTime slot = LocalDate.now(clock).plusDays(2).atTime(15, 0);

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                try {
                    booking.book(patientId, doctorId, slot);
                    return true;
                } catch (Exception e) {
                    return false; // rejected (slot taken)
                }
            }));
        }
        ready.await();
        go.countDown();

        int wins = 0;
        for (Future<Boolean> f : results) {
            if (f.get(30, TimeUnit.SECONDS)) wins++;
        }
        pool.shutdown();

        assertEquals(1, wins, "exactly one request should succeed");
        assertEquals(1, appointments.findByDoctorIdAndSlotStartBetween(doctorId, slot, slot).size(),
                "exactly one row should exist for the slot");
    }
}
