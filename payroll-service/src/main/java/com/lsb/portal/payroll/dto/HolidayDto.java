package com.lsb.portal.payroll.dto;

import java.time.LocalDate;

public record HolidayDto(Long id, LocalDate date, String name) {
}
