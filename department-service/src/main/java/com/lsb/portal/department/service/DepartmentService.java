package com.lsb.portal.department.service;

import com.lsb.portal.department.dto.DepartmentRequest;
import com.lsb.portal.department.dto.DepartmentResponse;
import com.lsb.portal.department.entity.Department;
import com.lsb.portal.department.exception.ConflictException;
import com.lsb.portal.department.exception.NotFoundException;
import com.lsb.portal.department.repository.DepartmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Business logic lives here, not in the controller.
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor   // Lombok: constructor for every final field = constructor injection
public class DepartmentService {

    private final DepartmentRepository repository;

    public List<DepartmentResponse> findAll() {
        return repository.findAll(Sort.by("name")).stream()
                .map(DepartmentResponse::from)
                .toList();
    }

    public DepartmentResponse findById(Long id) {
        return DepartmentResponse.from(getOrThrow(id));
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        if (repository.existsByCode(request.code())) {
            throw new ConflictException("Department code '" + request.code() + "' already exists");
        }
        Department saved = repository.save(
                new Department(request.code(), request.name(), request.description()));
        return DepartmentResponse.from(saved);
    }

    @Transactional
    public DepartmentResponse update(Long id, DepartmentRequest request) {
        Department department = getOrThrow(id);
        if (repository.existsByCodeAndIdNot(request.code(), id)) {
            throw new ConflictException("Department code '" + request.code() + "' already exists");
        }
        department.setCode(request.code());
        department.setName(request.name());
        department.setDescription(request.description());
        return DepartmentResponse.from(department);   // no save() needed: the transaction writes the changes
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(getOrThrow(id));
    }

    private Department getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Department " + id + " not found"));
    }
}
