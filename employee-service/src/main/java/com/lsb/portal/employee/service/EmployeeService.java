package com.lsb.portal.employee.service;

import com.lsb.portal.employee.dto.EmployeeMapper;
import com.lsb.portal.employee.dto.EmployeeRequest;
import com.lsb.portal.employee.dto.EmployeeResponse;
import com.lsb.portal.employee.entity.Employee;
import com.lsb.portal.employee.exception.BadRequestException;
import com.lsb.portal.employee.exception.ConflictException;
import com.lsb.portal.employee.exception.NotFoundException;
import com.lsb.portal.employee.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.lsb.portal.employee.repository.EmployeeRepository.inDepartment;
import static com.lsb.portal.employee.repository.EmployeeRepository.nameContains;

// Business logic lives here, not in the controller.
// readOnly = true for every method by default (faster, no dirty checking); writes override it.
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor   // Lombok: constructor for every final field = constructor injection
public class EmployeeService {

    private final EmployeeRepository repository;

    // Directory: optional filters + paging/sorting from the URL (?page=0&size=5&sort=lastName)
    public Page<EmployeeResponse> search(Long departmentId, String name, Pageable pageable) {
        return repository.findAll(inDepartment(departmentId).and(nameContains(name)), pageable)
                .map(EmployeeMapper::toResponse);
    }

    public EmployeeResponse findById(Long id) {
        return EmployeeMapper.toResponse(getOrThrow(id));
    }

    // The logged-in user: JWT "sub" → employee.keycloak_id
    public EmployeeResponse findByKeycloakId(String keycloakId) {
        return repository.findByKeycloakId(keycloakId)
                .map(EmployeeMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("No employee is linked to your account"));
    }

    // Used by leave-service (through Feign) to know who approves a leave request
    public EmployeeResponse findManager(Long employeeId) {
        Employee manager = getOrThrow(employeeId).getManager();
        if (manager == null) {
            throw new NotFoundException("Employee " + employeeId + " has no manager");
        }
        return EmployeeMapper.toResponse(manager);
    }

    @Transactional
    public EmployeeResponse create(EmployeeRequest request) {
        if (repository.existsByEmail(request.email())) {
            throw new ConflictException("Email '" + request.email() + "' already exists");
        }
        Employee employee = new Employee(request.firstName(), request.lastName(), request.email());
        EmployeeMapper.copy(request, employee);
        employee.setManager(findManagerOrNull(request.managerId()));
        return EmployeeMapper.toResponse(repository.save(employee));
    }

    @Transactional
    public EmployeeResponse update(Long id, EmployeeRequest request) {
        Employee employee = getOrThrow(id);
        if (repository.existsByEmailAndIdNot(request.email(), id)) {
            throw new ConflictException("Email '" + request.email() + "' already exists");
        }
        if (id.equals(request.managerId())) {
            throw new BadRequestException("An employee can't be their own manager");
        }
        EmployeeMapper.copy(request, employee);
        employee.setManager(findManagerOrNull(request.managerId()));
        return EmployeeMapper.toResponse(employee);   // no save() needed: the transaction writes the changes
    }

    @Transactional
    public void delete(Long id) {
        Employee employee = getOrThrow(id);
        if (repository.existsByManagerId(id)) {
            throw new ConflictException("Employee " + id + " still manages other employees");
        }
        repository.delete(employee);
    }

    private Employee findManagerOrNull(Long managerId) {
        if (managerId == null) {
            return null;
        }
        return repository.findById(managerId)
                .orElseThrow(() -> new BadRequestException("Manager " + managerId + " does not exist"));
    }

    private Employee getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Employee " + id + " not found"));
    }
}
