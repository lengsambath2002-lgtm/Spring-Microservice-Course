package com.lsb.portal.overtime.dto;

// assigned = what HR set (null = none); effective = what applies now
public record EmployeeCategoryResponse(Long employeeId, String assigned, CategoryResponse effective) {
}
