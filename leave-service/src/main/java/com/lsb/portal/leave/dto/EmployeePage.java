package com.lsb.portal.leave.dto;

import java.util.List;

// One page of GET /api/employees. Spring Data serializes a Page as
//   {"content":[...], "page":{"size":200, "number":0, "totalElements":4, "totalPages":1}}
public record EmployeePage(List<EmployeeDto> content, PageInfo page) {

    public record PageInfo(int size, int number, long totalElements, int totalPages) {
    }

    public boolean isLast() {
        return content == null || content.isEmpty() || page == null || page.number() + 1 >= page.totalPages();
    }
}
