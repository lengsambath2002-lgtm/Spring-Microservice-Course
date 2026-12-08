package com.lsb.portal.payroll.client;

import com.lsb.portal.payroll.dto.EmployeePage;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

// The caller's JWT is relayed by FeignConfig
@FeignClient(name = "employee-service", path = "/api/employees")
public interface EmployeeClient {

    @GetMapping
    EmployeePage getEmployees(@RequestParam("page") int page, @RequestParam("size") int size);
}
