package com.lsb.portal.attendance.client;

import com.lsb.portal.attendance.dto.EmployeeDto;
import com.lsb.portal.attendance.dto.EmployeePage;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

// Feign: the caller's JWT is relayed by FeignConfig, so employee-service applies the caller's own rights.
@FeignClient(name = "employee-service", path = "/api/employees")
public interface EmployeeClient {

    @GetMapping("/me")
    EmployeeDto me();

    @GetMapping("/{id}")
    EmployeeDto getEmployee(@PathVariable("id") Long id);

    @GetMapping
    EmployeePage getEmployees(@RequestParam("page") int page, @RequestParam("size") int size);
}
