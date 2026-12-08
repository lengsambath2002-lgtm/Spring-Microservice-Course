package com.lsb.portal.attendance.service;

import com.lsb.portal.attendance.dto.DeviceRegisterRequest;
import com.lsb.portal.attendance.dto.EmployeeDto;
import com.lsb.portal.attendance.entity.AttendancePolicy;
import com.lsb.portal.attendance.entity.Device;
import com.lsb.portal.attendance.entity.DeviceStatus;
import com.lsb.portal.attendance.entity.EmployeeAttendanceSetting;
import com.lsb.portal.attendance.exception.ConflictException;
import com.lsb.portal.attendance.repository.DeviceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DeviceServiceTest {

    @Mock DeviceRepository repository;
    @Mock AttendancePolicyService policies;
    @Mock WorkScheduleService schedules;

    DeviceService service;
    AttendancePolicy policy = new AttendancePolicy();
    static final EmployeeDto ALICE = new EmployeeDto(2L, "Alice", null, null, null, "FULL_TIME", true);
    static final DeviceRegisterRequest PHONE = new DeviceRegisterRequest("phone-1", "android", "Pixel", "15");

    @BeforeEach
    void setUp() {
        service = new DeviceService(repository, policies, schedules);
        when(policies.get()).thenReturn(policy);
        when(schedules.settingOf(anyLong())).thenAnswer(i -> new EmployeeAttendanceSetting(i.getArgument(0)));
        when(schedules.multipleDevicesAllowed(any(), any())).thenAnswer(i -> policy.isAllowMultipleDevices());
        when(repository.findByEmployeeIdAndDeviceId(anyLong(), anyString())).thenReturn(Optional.empty());
        when(repository.findByEmployeeIdOrderByCreatedAtDesc(anyLong())).thenReturn(List.of());
        when(repository.findByDeviceId(anyString())).thenReturn(List.of());
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    static Device device(Long id, Long employeeId, DeviceStatus status) {
        Device d = new Device();
        d.setId(id);
        d.setEmployeeId(employeeId);
        d.setDeviceId("phone-1");
        d.setStatus(status);
        return d;
    }

    @Test
    void firstDevice_isActiveAtOnce_whenThePolicySaysSo() {
        assertThat(service.register(ALICE, PHONE).getStatus()).isEqualTo(DeviceStatus.ACTIVE);
        policy.setAutoApproveFirstDevice(false);
        assertThat(service.register(ALICE, PHONE).getStatus()).isEqualTo(DeviceStatus.PENDING);
    }

    @Test
    void secondDevice_waitsForHr() {
        when(repository.findByEmployeeIdOrderByCreatedAtDesc(2L)).thenReturn(List.of(device(9L, 2L, DeviceStatus.ACTIVE)));
        assertThat(service.register(ALICE, new DeviceRegisterRequest("phone-2", "ios", null, null)).getStatus())
                .isEqualTo(DeviceStatus.PENDING);
    }

    @Test
    void phoneActiveForSomeoneElse_waitsForHr() {
        when(repository.findByDeviceId("phone-1")).thenReturn(List.of(device(5L, 3L, DeviceStatus.ACTIVE)));
        assertThat(service.register(ALICE, PHONE).getStatus()).isEqualTo(DeviceStatus.PENDING);
    }

    @Test
    void rejectedPhone_cantRegisterAgain_unlessMultipleDevicesAreAllowed() {
        Device rejected = device(7L, 2L, DeviceStatus.INACTIVE);
        when(repository.findByEmployeeIdAndDeviceId(2L, "phone-1")).thenReturn(Optional.of(rejected));
        assertThatThrownBy(() -> service.register(ALICE, PHONE)).isInstanceOf(ConflictException.class);
        policy.setAllowMultipleDevices(true);
        assertThat(service.register(ALICE, PHONE).getStatus()).isEqualTo(DeviceStatus.PENDING);
    }

    @Test
    void approve_handsThePhoneOver_andSwitchesOffOtherPhones() {
        Device pending = device(1L, 2L, DeviceStatus.PENDING);
        Device bobsOld = device(2L, 3L, DeviceStatus.ACTIVE);
        Device alicesOther = device(3L, 2L, DeviceStatus.ACTIVE);
        alicesOther.setDeviceId("phone-old");
        when(repository.findById(1L)).thenReturn(Optional.of(pending));
        when(repository.findByDeviceId("phone-1")).thenReturn(List.of(pending, bobsOld));
        when(repository.findByEmployeeIdOrderByCreatedAtDesc(2L)).thenReturn(List.of(pending, alicesOther));

        service.approve(1L, "hana");

        assertThat(pending.getStatus()).isEqualTo(DeviceStatus.ACTIVE);
        assertThat(pending.getDecidedBy()).isEqualTo("hana");
        assertThat(bobsOld.getStatus()).isEqualTo(DeviceStatus.INACTIVE);
        assertThat(alicesOther.getStatus()).isEqualTo(DeviceStatus.INACTIVE);
    }

    @Test
    void approve_keepsOtherPhones_whenMultipleDevicesAreAllowed() {
        policy.setAllowMultipleDevices(true);
        Device pending = device(1L, 2L, DeviceStatus.PENDING);
        Device alicesOther = device(3L, 2L, DeviceStatus.ACTIVE);
        when(repository.findById(1L)).thenReturn(Optional.of(pending));
        when(repository.findByEmployeeIdOrderByCreatedAtDesc(2L)).thenReturn(List.of(pending, alicesOther));

        service.approve(1L, "hana");

        assertThat(alicesOther.getStatus()).isEqualTo(DeviceStatus.ACTIVE);
    }
}
