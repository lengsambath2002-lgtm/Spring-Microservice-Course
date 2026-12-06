package com.lsb.portal.department.dto;

import com.lsb.portal.department.entity.Department;

// What the API returns. Never return the entity itself: the DTO decides what the client sees.
public record DepartmentResponse(Long id, String code, String name, String description) {

    public static DepartmentResponse from(Department d) {
        return new DepartmentResponse(d.getId(), d.getCode(), d.getName(), d.getDescription());
    }
}
