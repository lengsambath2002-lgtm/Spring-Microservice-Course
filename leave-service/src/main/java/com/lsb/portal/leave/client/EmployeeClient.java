package com.lsb.portal.leave.client;

import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.dto.EmployeePage;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

// Topic 8 (Feign): just an interface; Feign writes the HTTP code at runtime.
// name = "employee-service" → no URL: Spring Cloud LoadBalancer asks Eureka (topic 9) where it runs.
// The caller's JWT is added to every call by FeignConfig.bearerTokenRelay().
@FeignClient(name = "employee-service", path = "/api/employees")
public interface EmployeeClient {

    @GetMapping("/me")
    EmployeeDto me();                                   // the employee behind the forwarded token

    @GetMapping("/{id}")
    EmployeeDto getEmployee(@PathVariable("id") Long id);

    // The employee directory, one page at a time (used by HR's "initialize balances")
    @GetMapping
    EmployeePage getEmployees(@RequestParam("page") int page, @RequestParam("size") int size);
}
