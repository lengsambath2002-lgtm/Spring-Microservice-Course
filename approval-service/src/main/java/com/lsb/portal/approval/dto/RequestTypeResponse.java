package com.lsb.portal.approval.dto;

import com.lsb.portal.approval.entity.RequestType;

public record RequestTypeResponse(String code, String name, String serviceName, String checkPath, boolean active) {

    public static RequestTypeResponse from(RequestType t) {
        return new RequestTypeResponse(t.getCode(), t.getName(), t.getServiceName(), t.getCheckPath(), t.isActive());
    }
}
