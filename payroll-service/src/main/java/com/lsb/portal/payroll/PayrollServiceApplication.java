package com.lsb.portal.payroll;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

// Payroll (ported from bizweb salary import + month working days): HR uploads the monthly salaries,
// the service prices the APPROVED overtime of the period (overtime-service) with HR-editable rules.
// As in bizweb, salaries are NOT stored: they are used for the calculation and forgotten.
@SpringBootApplication
@EnableFeignClients
public class PayrollServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayrollServiceApplication.class, args);
    }
}
