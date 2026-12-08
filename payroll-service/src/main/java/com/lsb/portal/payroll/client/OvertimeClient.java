package com.lsb.portal.payroll.client;

import com.lsb.portal.payroll.dto.OvertimeDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

// Dates as ISO strings: Feign would format a LocalDate query param as "12/2/26"
@FeignClient(name = "overtime-service", path = "/api/overtime")
public interface OvertimeClient {

    @GetMapping
    List<OvertimeDto> search(@RequestParam("status") String status, @RequestParam("from") String from,
                             @RequestParam("to") String to);
}
