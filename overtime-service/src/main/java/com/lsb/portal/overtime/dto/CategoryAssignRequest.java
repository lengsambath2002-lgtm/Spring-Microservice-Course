package com.lsb.portal.overtime.dto;

// PUT /api/overtime/employees/{id}/category. null = back to the policy's default category.
public record CategoryAssignRequest(String categoryCode) {
}
