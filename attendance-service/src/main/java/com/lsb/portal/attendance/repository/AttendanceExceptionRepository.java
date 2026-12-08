package com.lsb.portal.attendance.repository;

import com.lsb.portal.attendance.entity.AttendanceException;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface AttendanceExceptionRepository extends JpaRepository<AttendanceException, Long> {

    // every exception that touches [from, to]
    List<AttendanceException> findByStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDate(LocalDate to, LocalDate from);

    List<AttendanceException> findByEmployeeIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(Long employeeId,
                                                                                                    LocalDate to,
                                                                                                    LocalDate from);
}
