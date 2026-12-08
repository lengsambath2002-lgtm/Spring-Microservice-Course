package com.lsb.portal.attendance.controller;

import com.lsb.portal.attendance.dto.DeviceRegisterRequest;
import com.lsb.portal.attendance.dto.DeviceResponse;
import com.lsb.portal.attendance.entity.DeviceStatus;
import com.lsb.portal.attendance.service.DeviceService;
import com.lsb.portal.attendance.service.EmployeeLookup;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/attendance/devices")
@Tag(name = "Attendance devices")
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceService devices;
    private final EmployeeLookup employees;

    @PostMapping
    @PreAuthorize("hasRole('EMPLOYEE')")
    @Operation(summary = "Register my phone (first one may be approved at once, see the policy)")
    public DeviceResponse register(@Valid @RequestBody DeviceRegisterRequest request) {
        return DeviceResponse.from(devices.register(employees.me(), request));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public List<DeviceResponse> mine() {
        return devices.mine(employees.me().id()).stream().map(DeviceResponse::from).toList();
    }

    @GetMapping
    @PreAuthorize("hasRole('HR_ADMIN')")
    @Operation(summary = "All devices, or ?status=PENDING for the ones waiting for HR")
    public List<DeviceResponse> list(@RequestParam(required = false) DeviceStatus status) {
        return devices.list(status).stream().map(DeviceResponse::from).toList();
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('HR_ADMIN')")
    public DeviceResponse approve(@PathVariable Long id, Authentication auth) {
        return DeviceResponse.from(devices.approve(id, auth.getName()));
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('HR_ADMIN')")
    public DeviceResponse reject(@PathVariable Long id, Authentication auth) {
        return DeviceResponse.from(devices.reject(id, auth.getName()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('HR_ADMIN')")
    public void delete(@PathVariable Long id) {
        devices.delete(id);
    }
}
