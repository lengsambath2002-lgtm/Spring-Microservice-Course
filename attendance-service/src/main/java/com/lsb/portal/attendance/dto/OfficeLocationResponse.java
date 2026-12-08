package com.lsb.portal.attendance.dto;

import com.lsb.portal.attendance.entity.OfficeLocation;

public record OfficeLocationResponse(Long id, String name, double latitude, double longitude, double radiusMeters,
                                     boolean active) {

    public static OfficeLocationResponse from(OfficeLocation l) {
        return new OfficeLocationResponse(l.getId(), l.getName(), l.getLatitude(), l.getLongitude(),
                l.getRadiusMeters(), l.isActive());
    }
}
