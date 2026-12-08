package com.lsb.portal.approval.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Company-wide approval rules (one row, HR edits it with PUT /api/approvals/settings)
@Entity
@Table(name = "approval_settings")
@Getter
@Setter
@NoArgsConstructor
public class ApprovalSettings {

    public static final long ID = 1L;

    @Id
    private Long id = ID;

    // Longest approval line, and how far up the manager chain the fallback goes
    private int maxLevels = 5;

    // HR may approve / reject a request at any level (otherwise only once the managers are done)
    private boolean hrCanDecideAnyStage = true;
}
