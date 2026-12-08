package com.lsb.portal.attendance.config;

import com.lsb.portal.attendance.entity.WorkSchedule;
import com.lsb.portal.attendance.repository.WorkScheduleRepository;
import com.lsb.portal.attendance.service.AttendancePolicyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;

// First start only: bizweb's defaults, so the service works out of the box. HR changes them afterwards
// (nothing here runs again once the tables have data). Office locations are NOT seeded: HR adds the real ones.
@Slf4j
@Component
@RequiredArgsConstructor
public class AttendanceSettingsSeeder implements ApplicationRunner {

    private final AttendancePolicyService policies;
    private final WorkScheduleRepository schedules;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        policies.get();
        if (schedules.count() == 0) {
            schedules.save(new WorkSchedule("Full time 08:00-17:00", "FULL_TIME", LocalTime.of(8, 0), LocalTime.of(17, 0), true));
            schedules.save(new WorkSchedule("Part time 08:00-12:00", "PART_TIME", LocalTime.of(8, 0), LocalTime.of(12, 0), true));
            log.info("Seeded the default work schedules");
        }
    }
}
