package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.EmployeeDto;
import com.lsb.portal.attendance.dto.ScanRequest;
import com.lsb.portal.attendance.dto.ScanResponse;
import com.lsb.portal.attendance.entity.Attendance;
import com.lsb.portal.attendance.entity.AttendancePolicy;
import com.lsb.portal.attendance.entity.EmployeeAttendanceSetting;
import com.lsb.portal.attendance.entity.OfficeLocation;
import com.lsb.portal.attendance.entity.ScanType;
import com.lsb.portal.attendance.entity.WorkSchedule;
import com.lsb.portal.attendance.exception.BadRequestException;
import com.lsb.portal.attendance.exception.ForbiddenException;
import com.lsb.portal.attendance.repository.AttendanceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// The scan rules of bizweb recordScanCheckIn, with every check driven by the policy
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AttendanceServiceTest {

    @Mock AttendanceRepository repository;
    @Mock AttendancePolicyService policies;
    @Mock WorkScheduleService schedules;
    @Mock OfficeLocationService locations;
    @Mock DeviceService devices;
    @Mock AttendanceExceptionService exceptions;
    @Mock EmployeeLookup employees;
    @Mock LeaveLookup leaves;

    AttendanceService service;
    AttendancePolicy policy = new AttendancePolicy();
    EmployeeAttendanceSetting setting = new EmployeeAttendanceSetting(2L);
    OfficeLocation office = new OfficeLocation();
    static final LocalDate TODAY = LocalDate.of(2027, 3, 3);
    static final EmployeeDto ALICE = new EmployeeDto(2L, "Alice Wong", "a@lsb.com", 1L, null, "FULL_TIME", true);

    @BeforeEach
    void setUp() {
        service = new AttendanceService(repository, policies, schedules, locations, devices, exceptions, employees, leaves);
        office.setName("HQ");
        office.setRadiusMeters(100);
        when(employees.me()).thenReturn(ALICE);
        when(policies.get()).thenReturn(policy);
        when(policies.today(policy)).thenReturn(TODAY);
        when(policies.now(policy)).thenReturn(LocalTime.of(8, 5));
        when(schedules.settingOf(2L)).thenReturn(setting);
        when(schedules.scheduleFor(2L, "FULL_TIME"))
                .thenReturn(new WorkSchedule("Office", "FULL_TIME", LocalTime.of(8, 0), LocalTime.of(17, 0), true));
        when(repository.findByEmployeeIdAndDate(2L, TODAY)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    void officeAt(double metres) {
        when(locations.nearest(anyDouble(), anyDouble()))
                .thenReturn(Optional.of(new OfficeLocationService.Nearest(office, metres)));
    }

    static ScanRequest at(String os) {
        return new ScanRequest(11.55, 104.92, os, "phone-1", null);
    }

    @Test
    void insideTheZone_recordsTheScanWithTheScheduleTimes() {
        officeAt(42.37);
        ScanResponse r = service.scan(ScanType.CHECK_IN, at("android"));

        ArgumentCaptor<Attendance> saved = ArgumentCaptor.forClass(Attendance.class);
        verify(repository).save(saved.capture());
        Attendance day = saved.getValue();
        assertThat(day.getDate()).isEqualTo(TODAY);
        assertThat(day.getStartTime()).isEqualTo(LocalTime.of(8, 0));
        assertThat(day.getScans()).hasSize(1);
        assertThat(day.getScans().getFirst().source()).isEqualTo("DEVICE");
        assertThat(r.locationName()).isEqualTo("HQ");
        assertThat(r.distanceMeters()).isEqualTo(42.4);
        verify(devices).requireActive(2L, "phone-1");
    }

    @Test
    void outsideTheZone_isRefused() {
        officeAt(130);
        assertThatThrownBy(() -> service.scan(ScanType.CHECK_IN, at("android")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("130m from HQ").hasMessageContaining("limit: 100m");
        verify(repository, never()).save(any());
    }

    @Test
    void iPhones_getThePolicyExtraMetres() {
        officeAt(130);
        assertThat(service.scan(ScanType.CHECK_IN, at("iOS")).type()).isEqualTo(ScanType.CHECK_IN);   // 100 + 40
        policy.setIosExtraMeters(10);
        assertThatThrownBy(() -> service.scan(ScanType.CHECK_IN, at("ios"))).isInstanceOf(BadRequestException.class);
    }

    @Test
    void locationCheck_canBeSwitchedOff_byPolicyOrForOneEmployee() {
        officeAt(5000);
        policy.setRequireLocation(false);
        assertThat(service.scan(ScanType.CHECK_OUT, at("android")).distanceMeters()).isEqualTo(5000);

        policy.setRequireLocation(true);
        setting.setExemptFromLocation(true);
        assertThat(service.scan(ScanType.CHECK_OUT, new ScanRequest(null, null, null, "phone-1", null)).type())
                .isEqualTo(ScanType.CHECK_OUT);
    }

    @Test
    void missingCoordinates_whenRequired_isABadRequest() {
        assertThatThrownBy(() -> service.scan(ScanType.CHECK_IN, new ScanRequest(null, null, null, "phone-1", null)))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("latitude");
    }

    @Test
    void unapprovedDevice_isRefused_unlessThePolicyDoesNotRequireOne() {
        officeAt(10);
        doThrow(new ForbiddenException("HR must approve it first")).when(devices).requireActive(2L, "phone-1");
        assertThatThrownBy(() -> service.scan(ScanType.CHECK_IN, at("android"))).isInstanceOf(ForbiddenException.class);

        policy.setRequireRegisteredDevice(false);
        assertThat(service.scan(ScanType.CHECK_IN, at("android")).type()).isEqualTo(ScanType.CHECK_IN);
    }

    @Test
    void scanKey_mustMatchWhenHrSetOne() {
        officeAt(10);
        policy.setScanKeyHash(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("QR-2027"));
        assertThatThrownBy(() -> service.scan(ScanType.CHECK_IN, at("android")))
                .isInstanceOf(BadRequestException.class).hasMessage("Invalid scan key");
        assertThat(service.scan(ScanType.CHECK_IN, new ScanRequest(11.55, 104.92, null, "phone-1", "QR-2027")).type())
                .isEqualTo(ScanType.CHECK_IN);
    }

    @Test
    void deactivatedEmployee_cantScan() {
        when(employees.me()).thenReturn(new EmployeeDto(2L, "Alice", null, null, null, "FULL_TIME", false));
        assertThatThrownBy(() -> service.scan(ScanType.CHECK_IN, at("android"))).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void reportRange_isChecked() {
        assertThatThrownBy(() -> AttendanceService.checkRange(TODAY, TODAY.minusDays(1), 366)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> AttendanceService.checkRange(TODAY, TODAY.plusDays(400), 366)).isInstanceOf(BadRequestException.class);
        AttendanceService.checkRange(TODAY, TODAY.plusDays(400), 500);        // HR raised maxReportDays
        assertThatThrownBy(() -> AttendanceService.checkRange(TODAY, TODAY.plusDays(40), 31)).isInstanceOf(BadRequestException.class);
    }
}
