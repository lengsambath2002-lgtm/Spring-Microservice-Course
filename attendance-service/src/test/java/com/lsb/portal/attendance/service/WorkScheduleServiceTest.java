package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.WorkScheduleRequest;
import com.lsb.portal.attendance.entity.AttendancePolicy;
import com.lsb.portal.attendance.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// bizweb's minimum hours per work type, now read from the policy
class WorkScheduleServiceTest {

    final AttendancePolicy policy = new AttendancePolicy();

    static WorkScheduleRequest req(String type, int fromHour, int toHour) {
        return new WorkScheduleRequest("x", type, LocalTime.of(fromHour, 0), LocalTime.of(toHour, 0), false, true);
    }

    @Test
    void fullTime_needsEightHours() {
        assertThatThrownBy(() -> WorkScheduleService.validate(req("FULL_TIME", 8, 15), policy))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("at least 8 hours");
        assertThatCode(() -> WorkScheduleService.validate(req("FULL_TIME", 8, 17), policy)).doesNotThrowAnyException();
    }

    @Test
    void partTime_needsFourHours_andHrCanChangeIt() {
        assertThatThrownBy(() -> WorkScheduleService.validate(req("PART_TIME", 8, 11), policy))
                .isInstanceOf(BadRequestException.class);
        policy.setMinPartTimeHours(3);
        assertThatCode(() -> WorkScheduleService.validate(req("PART_TIME", 8, 11), policy)).doesNotThrowAnyException();
    }

    @Test
    void endMustBeAfterStart() {
        assertThatThrownBy(() -> WorkScheduleService.validate(req("FULL_TIME", 22, 6), policy))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("after startTime");
    }
}
