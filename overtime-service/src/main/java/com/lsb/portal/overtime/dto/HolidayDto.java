package com.lsb.portal.overtime.dto;

import java.time.LocalDate;

public record HolidayDto(Long id, LocalDate date, String name) {
}
