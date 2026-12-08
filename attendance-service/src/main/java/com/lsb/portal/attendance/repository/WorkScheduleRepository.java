package com.lsb.portal.attendance.repository;

import com.lsb.portal.attendance.entity.WorkSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkScheduleRepository extends JpaRepository<WorkSchedule, Long> {

    List<WorkSchedule> findAllByOrderByName();

    Optional<WorkSchedule> findFirstByWorkTypeAndDefaultForWorkTypeTrueAndActiveTrue(String workType);

    List<WorkSchedule> findByWorkTypeAndDefaultForWorkTypeTrue(String workType);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    boolean existsByNameIgnoreCase(String name);
}
