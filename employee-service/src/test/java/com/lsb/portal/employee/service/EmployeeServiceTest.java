package com.lsb.portal.employee.service;

import com.lsb.portal.employee.dto.EmployeeRequest;
import com.lsb.portal.employee.entity.Employee;
import com.lsb.portal.employee.exception.BadRequestException;
import com.lsb.portal.employee.exception.ConflictException;
import com.lsb.portal.employee.exception.NotFoundException;
import com.lsb.portal.employee.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Topic 5: a plain unit test. No Spring at all: Mockito gives the service a fake repository.
@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock
    EmployeeRepository repository;

    @InjectMocks
    EmployeeService service;

    static EmployeeRequest request(Long managerId) {
        return new EmployeeRequest("Alice", "Smith", "alice@lsb.com", "Engineer", null, 1L, managerId, null);
    }

    @Test
    void create_duplicateEmail_isConflict() {
        when(repository.existsByEmail("alice@lsb.com")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(null))).isInstanceOf(ConflictException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void create_unknownManager_isBadRequest() {
        when(repository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(request(42L))).isInstanceOf(BadRequestException.class);
    }

    @Test
    void create_setsTheManager() {
        Employee bob = new Employee("Bob", "Jones", "bob@lsb.com");
        when(repository.findById(1L)).thenReturn(Optional.of(bob));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.create(request(1L));

        verify(repository).save(org.mockito.ArgumentMatchers.argThat(e -> e.getManager() == bob));
    }

    @Test
    void findManager_withoutManager_isNotFound() {
        when(repository.findById(1L)).thenReturn(Optional.of(new Employee("Ceo", "Boss", "ceo@lsb.com")));

        assertThatThrownBy(() -> service.findManager(1L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void update_ownManager_isBadRequest() {
        when(repository.findById(5L)).thenReturn(Optional.of(new Employee("A", "B", "a@lsb.com")));

        assertThatThrownBy(() -> service.update(5L, request(5L))).isInstanceOf(BadRequestException.class);
    }

    @Test
    void delete_managerOfOthers_isConflict() {
        when(repository.findById(1L)).thenReturn(Optional.of(new Employee("Bob", "Jones", "bob@lsb.com")));
        when(repository.existsByManagerId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(ConflictException.class);
    }
}
