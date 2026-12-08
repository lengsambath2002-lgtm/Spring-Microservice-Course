package com.lsb.portal.approval.controller;

import com.lsb.portal.approval.dto.ApprovalLineRequest;
import com.lsb.portal.approval.dto.ApprovalLineResponse;
import com.lsb.portal.approval.dto.BulkApprovalLineRequest;
import com.lsb.portal.approval.dto.EmployeeDto;
import com.lsb.portal.approval.service.ApprovalLineService;
import com.lsb.portal.approval.service.EmployeeLookup;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Approval lines: everyone reads, HR changes. ?type=LEAVE / OVERTIME (none = the line for ALL types).
@RestController
@RequestMapping("/api/approvals")
@Tag(name = "Approval lines")
@RequiredArgsConstructor
public class ApprovalLineController {

    private final ApprovalLineService lines;
    private final EmployeeLookup employees;

    @GetMapping("/lines/me")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ApprovalLineResponse myLine(@RequestParam(required = false) String type) {
        return lines.line(employees.me().id(), type);
    }

    @GetMapping("/lines/{employeeId}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ApprovalLineResponse line(@PathVariable Long employeeId, @RequestParam(required = false) String type) {
        return lines.line(employeeId, type);
    }

    @PutMapping("/lines/{employeeId}")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "Set an employee's line, e.g. {approvers:[{level:1,approverId:2}]}; [] = back to the fallback")
    public ApprovalLineResponse assign(@PathVariable Long employeeId, @RequestParam(required = false) String type,
                                       @Valid @RequestBody ApprovalLineRequest request) {
        return lines.assign(employeeId, type, request.approvers());
    }

    @PutMapping("/lines")
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "The same line for several employees")
    public List<ApprovalLineResponse> assignToMany(@Valid @RequestBody BulkApprovalLineRequest request) {
        return lines.assignToMany(request.employeeIds(), request.requestType(), request.approvers());
    }

    @GetMapping("/team")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "People I manage or approve for")
    public List<EmployeeDto> team() {
        return lines.team(employees.me());
    }
}
