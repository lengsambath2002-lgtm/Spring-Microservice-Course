package com.lsb.portal.approval.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

// One approver of an approval, with name and e-mail as they were when the approval was made
// (so events can say who must act without another call to employee-service)
@Embeddable
public record Approver(@Column(name = "approver_id") Long id, String fullName, String email) {
}
