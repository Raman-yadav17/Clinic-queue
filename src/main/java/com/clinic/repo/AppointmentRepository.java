package com.clinic.repo;

import com.clinic.model.Appointment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    boolean existsByDoctorIdAndSlotStart(Long doctorId, LocalDateTime slotStart);

    boolean existsByDoctorId(Long doctorId);

    /** Used to check a doctor may only open patients they actually have an appointment with. */
    boolean existsByDoctorIdAndPatientId(Long doctorId, Long patientId);

    @EntityGraph(attributePaths = {"doctor", "patient"})
    List<Appointment> findByDoctorIdAndSlotStartBetweenOrderBySlotStart(Long doctorId, LocalDateTime from, LocalDateTime to);

    List<Appointment> findByDoctorIdAndSlotStartBetween(Long doctorId, LocalDateTime from, LocalDateTime to);

    @EntityGraph(attributePaths = {"doctor", "patient"})
    List<Appointment> findByPatientIdOrderBySlotStartDesc(Long patientId);

    @EntityGraph(attributePaths = {"doctor", "patient"})
    List<Appointment> findBySlotStartBetweenOrderBySlotStart(LocalDateTime from, LocalDateTime to);
}
