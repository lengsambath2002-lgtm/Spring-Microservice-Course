package com.lsb.portal.attendance.dto;

import java.util.List;

// One page of GET /api/employees (Spring Boot 4 Page JSON: {"content": [...], "page": {...}})
public record EmployeePage(List<EmployeeDto> content, PageInfo page) {

    public record PageInfo(int size, int number, long totalElements, int totalPages) {
    }

    public boolean isLast() {
        return page == null || page.number() + 1 >= page.totalPages();
    }
}
