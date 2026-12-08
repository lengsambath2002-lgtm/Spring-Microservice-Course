package com.lsb.portal.approval.client;

import com.lsb.portal.approval.dto.EmployeeDto;
import com.lsb.portal.approval.dto.EmployeePage;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "employee-service", path = "/api/employees")
public interface EmployeeClient {

    @GetMapping("/me")
    EmployeeDto me();

    @GetMapping("/{id}")
    EmployeeDto getEmployee(@PathVariable("id") Long id);

    @GetMapping
    EmployeePage getEmployees(@RequestParam("page") int page, @RequestParam("size") int size);
}
