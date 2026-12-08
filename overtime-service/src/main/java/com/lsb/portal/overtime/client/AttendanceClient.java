package com.lsb.portal.overtime.client;

import com.lsb.portal.overtime.dto.AttendanceSettingDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

// Work schedules live in attendance-service: weekday overtime starts after the schedule ends
@FeignClient(name = "attendance-service", path = "/api/attendance")
public interface AttendanceClient {

    @GetMapping("/me/settings")
    AttendanceSettingDto mySettings();
}
