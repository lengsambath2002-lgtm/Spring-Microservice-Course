package com.lsb.portal.approval.service;

import com.lsb.portal.approval.dto.ApprovalLineRequest;
import com.lsb.portal.approval.dto.ApprovalLineResponse;
import com.lsb.portal.approval.dto.ApprovalLineResponse.Source;
import com.lsb.portal.approval.dto.EmployeeDto;
import com.lsb.portal.approval.entity.ApprovalStep;
import com.lsb.portal.approval.exception.BadRequestException;
import com.lsb.portal.approval.exception.NotFoundException;
import com.lsb.portal.approval.repository.ApprovalStepRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// Approval lines (bizweb ManageUserSevice / FindLevelManager; before: employee-service).
// Which line applies to an employee's request of a given type:
//   1. the line HR set for that type (e.g. OVERTIME)
//   2. else the line HR set for ALL types
//   3. else the manager chain (manager, manager's manager, ... up to maxLevels)
// Deactivated approvers are skipped and the levels renumbered.
@Service
@RequiredArgsConstructor
public class ApprovalLineService {

    private final ApprovalStepRepository steps;
    private final EmployeeLookup employees;
    private final ApprovalSettingsService settings;

    public static String typeOrAll(String type) {
        return type == null || type.isBlank() ? ApprovalStep.ALL : type.trim().toUpperCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public ApprovalLineResponse line(Long employeeId, String requestType) {
        String type = typeOrAll(requestType);
        EmployeeDto employee = employees.employee(employeeId)
                .orElseThrow(() -> new NotFoundException("Employee " + employeeId + " not found"));
        List<ApprovalStep> assigned = steps.findByEmployeeIdAndRequestTypeOrderByLevel(employeeId, type);
        Source source = Source.ASSIGNED_FOR_TYPE;
        if (assigned.isEmpty() && !type.equals(ApprovalStep.ALL)) {
            assigned = steps.findByEmployeeIdAndRequestTypeOrderByLevel(employeeId, ApprovalStep.ALL);
            source = Source.ASSIGNED;
        } else if (type.equals(ApprovalStep.ALL)) {
            source = Source.ASSIGNED;
        }
        if (!assigned.isEmpty()) {
            List<EmployeeDto> approvers = assigned.stream()
                    .map(s -> employees.employee(s.getApproverId()))
                    .flatMap(Optional::stream)
                    .filter(EmployeeDto::isActive)                     // a leaver can't approve
                    .toList();
            return new ApprovalLineResponse(employeeId, type, source, numbered(approvers));
        }
        return new ApprovalLineResponse(employeeId, type, Source.MANAGER_CHAIN, numbered(managerChain(employee)));
    }

    // Manager, manager's manager, ... (stops at the top, at a loop, or at maxLevels)
    private List<EmployeeDto> managerChain(EmployeeDto employee) {
        int max = settings.get().getMaxLevels();
        List<EmployeeDto> chain = new ArrayList<>();
        Set<Long> seen = new HashSet<>(Set.of(employee.id()));
        Long next = employee.managerId();
        while (next != null && chain.size() < max && seen.add(next)) {
            EmployeeDto manager = employees.employee(next).orElse(null);
            if (manager == null) {
                break;
            }
            if (manager.isActive()) {
                chain.add(manager);
            }
            next = manager.managerId();
        }
        return chain;
    }

    private static List<ApprovalLineResponse.Step> numbered(List<EmployeeDto> approvers) {
        List<ApprovalLineResponse.Step> result = new ArrayList<>();
        for (int i = 0; i < approvers.size(); i++) {
            result.add(new ApprovalLineResponse.Step(i + 1, approvers.get(i)));
        }
        return result;
    }

    // Replace an employee's line for one type (ALL when type is empty). Levels must be 1, 2, 3...
    @Transactional
    public ApprovalLineResponse assign(Long employeeId, String requestType, List<ApprovalLineRequest.Step> requested) {
        String type = typeOrAll(requestType);
        if (!type.equals(ApprovalStep.ALL)) {
            settings.type(type);                                     // 404 for an unknown type
        }
        employees.employee(employeeId).orElseThrow(() -> new NotFoundException("Employee " + employeeId + " not found"));
        List<ApprovalLineRequest.Step> sorted = validate(employeeId, requested, settings.get().getMaxLevels());
        for (ApprovalLineRequest.Step step : sorted) {
            EmployeeDto approver = employees.employee(step.approverId())
                    .orElseThrow(() -> new BadRequestException("Approver " + step.approverId() + " does not exist"));
            if (!approver.isActive()) {
                throw new BadRequestException("Approver " + step.approverId() + " is deactivated");
            }
        }
        steps.deleteLine(employeeId, type);
        sorted.forEach(s -> steps.save(new ApprovalStep(employeeId, type, s.level(), s.approverId())));
        return line(employeeId, type);
    }

    @Transactional
    public List<ApprovalLineResponse> assignToMany(List<Long> employeeIds, String requestType,
                                                   List<ApprovalLineRequest.Step> requested) {
        return new LinkedHashSet<>(employeeIds).stream().map(id -> assign(id, requestType, requested)).toList();
    }

    static List<ApprovalLineRequest.Step> validate(Long employeeId, List<ApprovalLineRequest.Step> requested, int maxLevels) {
        if (requested.size() > maxLevels) {
            throw new BadRequestException("An approval line has at most " + maxLevels + " levels");
        }
        List<ApprovalLineRequest.Step> sorted = requested.stream()
                .sorted(Comparator.comparingInt(ApprovalLineRequest.Step::level))
                .toList();
        Set<Long> approvers = new HashSet<>();
        for (int i = 0; i < sorted.size(); i++) {
            ApprovalLineRequest.Step step = sorted.get(i);
            if (step.level() != i + 1) {
                throw new BadRequestException("Levels must be 1, 2, 3... without gaps or duplicates");
            }
            if (step.approverId().equals(employeeId)) {
                throw new BadRequestException("An employee can't approve their own requests");
            }
            if (!approvers.add(step.approverId())) {
                throw new BadRequestException("Approver " + step.approverId() + " appears at more than one level");
            }
        }
        return sorted;
    }

    // People I manage directly or am in the approval line of (any type), active only
    @Transactional(readOnly = true)
    public List<EmployeeDto> team(EmployeeDto me) {
        Set<Long> inMyLines = new HashSet<>();
        steps.findByApproverId(me.id()).forEach(s -> inMyLines.add(s.getEmployeeId()));
        Map<Long, EmployeeDto> team = new LinkedHashMap<>();
        for (EmployeeDto e : employees.all()) {
            if (e.isActive() && !e.id().equals(me.id()) && (me.id().equals(e.managerId()) || inMyLines.contains(e.id()))) {
                team.put(e.id(), e);
            }
        }
        return team.values().stream().sorted(Comparator.comparing(EmployeeDto::fullName)).toList();
    }
}
