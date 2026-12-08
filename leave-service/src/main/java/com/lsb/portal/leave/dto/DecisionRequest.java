package com.lsb.portal.leave.dto;

import jakarta.validation.constraints.Size;

// Optional body of approve / reject: a short note kept in the approval line and the history.
public record DecisionRequest(@Size(max = 500) String note) {

    public static final DecisionRequest NONE = new DecisionRequest(null);
}
