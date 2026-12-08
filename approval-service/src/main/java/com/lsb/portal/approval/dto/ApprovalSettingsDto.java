package com.lsb.portal.approval.dto;

import com.lsb.portal.approval.entity.ApprovalSettings;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record ApprovalSettingsDto(@Min(1) @Max(10) int maxLevels, boolean hrCanDecideAnyStage) {

    public static ApprovalSettingsDto from(ApprovalSettings s) {
        return new ApprovalSettingsDto(s.getMaxLevels(), s.isHrCanDecideAnyStage());
    }
}
