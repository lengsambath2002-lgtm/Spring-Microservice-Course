package com.lsb.portal.attendance.repository;

import com.lsb.portal.attendance.entity.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByEmployeeIdAndDate(Long employeeId, LocalDate date);

    List<Attendance> findByEmployeeIdAndDateBetweenOrderByDate(Long employeeId, LocalDate from, LocalDate to);

    List<Attendance> findByDateBetweenOrderByDate(LocalDate from, LocalDate to);

    boolean existsByScheduleId(Long scheduleId);
}
