package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.ExceptionRequest;
import com.lsb.portal.attendance.entity.AttendanceException;
import com.lsb.portal.attendance.exception.BadRequestException;
import com.lsb.portal.attendance.exception.NotFoundException;
import com.lsb.portal.attendance.repository.AttendanceExceptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AttendanceExceptionService {

    private final AttendanceExceptionRepository repository;
    private final EmployeeLookup employees;

    @Transactional(readOnly = true)
    public List<AttendanceException> list(LocalDate from, LocalDate to) {
        return repository.findByStartDateLessThanEqualAndEndDateGreaterThanEqualOrderByStartDate(to, from);
    }

    @Transactional(readOnly = true)
    public List<AttendanceException> of(Long employeeId, LocalDate from, LocalDate to) {
        return repository.findByEmployeeIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(employeeId, to, from);
    }

    @Transactional
    public AttendanceException create(ExceptionRequest r, String hr) {
        if (r.endDate().isBefore(r.startDate())) {
            throw new BadRequestException("endDate must not be before startDate");
        }
        employees.employee(r.employeeId());              // 404 if there is no such employee
        AttendanceException e = new AttendanceException();
        e.setEmployeeId(r.employeeId());
        e.setStartDate(r.startDate());
        e.setEndDate(r.endDate());
        e.setReason(r.reason().trim());
        e.setCreatedBy(hr);
        return repository.save(e);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Exception " + id + " not found")));
    }
}
