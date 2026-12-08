package com.lsb.portal.approval.config;

import com.lsb.portal.approval.entity.RequestType;
import com.lsb.portal.approval.repository.RequestTypeRepository;
import com.lsb.portal.approval.service.ApprovalSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// The request types the portal's services hand to approval-service. Added when missing; never overwritten.
@Component
@RequiredArgsConstructor
public class ApprovalSeeder implements ApplicationRunner {

    private final RequestTypeRepository types;
    private final ApprovalSettingsService settings;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        settings.get();
        for (RequestType t : List.of(
                new RequestType("LEAVE", "Leave", "leave-service", "/api/leaves/{id}/approval-check"),
                new RequestType("OVERTIME", "Overtime", "overtime-service", "/api/overtime/{id}/approval-check"))) {
            if (!types.existsById(t.getCode())) {
                types.save(t);
            }
        }
    }
}
