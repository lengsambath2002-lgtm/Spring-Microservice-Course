package com.lsb.portal.leave.config;

import com.lsb.portal.leave.dto.LeaveTypeRequest;
import com.lsb.portal.leave.repository.LeaveTypeRepository;
import com.lsb.portal.leave.service.LeavePolicyService;
import com.lsb.portal.leave.service.LeaveTypeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// First start only (empty leave_type table): the leave types and policy from bizweb HRMS.
// After that they belong to HR: change them through /api/leaves/types and /api/leaves/policy.
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class LeaveSettingsSeeder implements ApplicationRunner {

    private final LeaveTypeRepository repository;
    private final LeaveTypeService types;
    private final LeavePolicyService policies;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        policies.get();                                   // stores the default policy if there is none
        if (repository.count() > 0) {
            return;
        }
        // (name, description, days/year, min/request, max/request, manager levels, HR approval?, yearly limit?,
        //  annual-leave rules?, active)
        save("ANNUAL_LEAVE", new LeaveTypeRequest("Annual Leave", "Paid annual leave", 18, null, null, 2, false, true, true, true));
        save("SICK_LEAVE", new LeaveTypeRequest("Sick Leave", "3 days or more, with a certificate from the hospital", 7, 3.0, null, 1, true, true, false, true));
        save("SPECIAL_LEAVE", new LeaveTypeRequest("Special Leave", "Marriage, birth of a child, death in the immediate family", 7, null, 6.0, 1, true, true, false, true));
        save("MATERNITY_LEAVE", new LeaveTypeRequest("Maternity Leave", "90 days", 90, null, null, 1, true, true, false, true));
        save("WORK_RELATED_LEAVE", new LeaveTypeRequest("Work Related Leave", "Business trip, training... (no yearly limit)", 0, null, null, 1, false, false, false, true));
        log.info("Seeded {} leave types", repository.count());
    }

    private void save(String code, LeaveTypeRequest request) {
        types.save(code, request);
    }
}
