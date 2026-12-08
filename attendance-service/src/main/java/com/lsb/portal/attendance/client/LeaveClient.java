package com.lsb.portal.attendance.client;

import com.lsb.portal.attendance.dto.HolidayDto;
import com.lsb.portal.attendance.dto.LeaveCalendarPolicyDto;
import com.lsb.portal.attendance.dto.LeaveDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// leave-service owns weekends, holidays and leaves; attendance only reads them.
@FeignClient(name = "leave-service", path = "/api/leaves")
public interface LeaveClient {

    @GetMapping("/policy")
    LeaveCalendarPolicyDto policy();

    @GetMapping("/holidays")
    List<HolidayDto> holidays(@RequestParam("year") int year);

    // the caller's own requests (any employee)
    @GetMapping("/me")
    List<LeaveDto> myLeaves();

    // everyone's requests in a window (HR only). Dates as ISO strings (yyyy-MM-dd): Feign would
    // otherwise format a LocalDate in the short locale style ("12/2/26"), which leave-service rejects.
    @GetMapping
    List<LeaveDto> search(@RequestParam("status") String status,
                          @RequestParam("from") String from,
                          @RequestParam("to") String to);
}
