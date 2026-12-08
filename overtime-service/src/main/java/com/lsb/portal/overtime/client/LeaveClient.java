package com.lsb.portal.overtime.client;

import com.lsb.portal.overtime.dto.HolidayDto;
import com.lsb.portal.overtime.dto.LeaveCalendarPolicyDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// Weekend days and holidays live in leave-service (HR edits them once for every service)
@FeignClient(name = "leave-service", path = "/api/leaves")
public interface LeaveClient {

    @GetMapping("/policy")
    LeaveCalendarPolicyDto policy();

    @GetMapping("/holidays")
    List<HolidayDto> holidays(@RequestParam("year") int year);
}
