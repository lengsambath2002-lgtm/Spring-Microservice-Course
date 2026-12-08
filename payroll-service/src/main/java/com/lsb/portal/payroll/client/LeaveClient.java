package com.lsb.portal.payroll.client;

import com.lsb.portal.payroll.dto.HolidayDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// Holidays live in leave-service (their names decide the special-holiday meal fee)
@FeignClient(name = "leave-service", path = "/api/leaves")
public interface LeaveClient {

    @GetMapping("/holidays")
    List<HolidayDto> holidays(@RequestParam("year") int year);
}
