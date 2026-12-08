package com.lsb.portal.employee.dto;

import com.lsb.portal.employee.entity.Employee;
import com.lsb.portal.employee.entity.WorkType;

// Entity ↔ DTO in one place, so the controller and service never build JSON shapes by hand.
public final class EmployeeMapper {

    private EmployeeMapper() {
    }

    public static EmployeeResponse toResponse(Employee e) {
        // The CEO has no manager, so avoid calling getId() on null.
        // getManager().getId() does NOT load the manager row: Hibernate knows the id from the FK column.
        Long managerId = e.getManager() == null ? null : e.getManager().getId();
        return new EmployeeResponse(
                e.getId(),
                e.getFirstName(),
                e.getLastName(),
                e.getFullName(),
                e.getEmail(),
                e.getJobTitle(),
                e.getHireDate(),
                e.getDepartmentId(),
                managerId,
                e.getPhone(),
                e.getGender(),
                e.getDateOfBirth(),
                e.getLocalName(),
                e.getEducation(),
                e.getWorkType(),
                e.getContractType(),
                e.getContractStart(),
                e.getContractEnd(),
                e.getRemark(),
                e.isActive());
    }

    // Copies the simple fields. The manager is a relation, so the service sets it (it must load it first).
    public static void copy(EmployeeRequest request, Employee target) {
        target.setFirstName(request.firstName());
        target.setLastName(request.lastName());
        target.setEmail(request.email());
        target.setJobTitle(request.jobTitle());
        target.setHireDate(request.hireDate());
        target.setDepartmentId(request.departmentId());
        target.setKeycloakId(request.keycloakId());
        target.setPhone(request.phone());
        target.setGender(request.gender());
        target.setDateOfBirth(request.dateOfBirth());
        target.setLocalName(request.localName());
        target.setEducation(request.education());
        target.setWorkType(request.workType() == null ? WorkType.FULL_TIME : request.workType());
        target.setContractType(request.contractType());
        target.setContractStart(request.contractStart());
        target.setContractEnd(request.contractEnd());
        target.setRemark(request.remark());
    }
}
