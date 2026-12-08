package com.lsb.portal.approval.service;

import com.lsb.portal.approval.dto.RequestTypeRequest;
import com.lsb.portal.approval.entity.RequestType;
import com.lsb.portal.approval.exception.BadRequestException;
import com.lsb.portal.approval.repository.ApprovalSettingsRepository;
import com.lsb.portal.approval.repository.RequestTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Request types are data: HR adds new ones and changes the existing ones
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ApprovalSettingsServiceTest {

    @Mock ApprovalSettingsRepository settings;
    @Mock RequestTypeRepository types;

    ApprovalSettingsService service;
    RequestType leave = new RequestType("LEAVE", "Leave", "leave-service", "/api/leaves/{id}/approval-check");

    @BeforeEach
    void setUp() {
        service = new ApprovalSettingsService(settings, types);
        when(types.findById("LEAVE")).thenReturn(Optional.of(leave));
        when(types.findById("BUSINESS_TRIP")).thenReturn(Optional.empty());
        when(types.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void hrAddsANewType() {
        RequestType trip = service.updateType("business_trip",
                new RequestTypeRequest("Business trip", true, "trip-service", "/api/trips/{id}/approval-check"));
        assertThat(trip.getCode()).isEqualTo("BUSINESS_TRIP");
        assertThat(trip.getServiceName()).isEqualTo("trip-service");
        assertThat(trip.isActive()).isTrue();
    }

    @Test
    void aNewTypeNeedsItsService_andAProperCode() {
        assertThatThrownBy(() -> service.updateType("BUSINESS_TRIP", new RequestTypeRequest("Trip", true, null, null)))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("serviceName");
        assertThatThrownBy(() -> service.updateType("all", new RequestTypeRequest("x", true, "x-service", null)))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.updateType("a b", new RequestTypeRequest("x", true, "x-service", null)))
                .isInstanceOf(BadRequestException.class);
        verify(types, never()).save(any());
    }

    @Test
    void hrChangesAnExistingType_andCanDropItsCheck() {
        service.updateType("LEAVE", new RequestTypeRequest("Leave request", false, null, ""));
        assertThat(leave.getName()).isEqualTo("Leave request");
        assertThat(leave.isActive()).isFalse();
        assertThat(leave.getServiceName()).isEqualTo("leave-service");     // kept
        assertThat(leave.getCheckPath()).isNull();                          // "" = no check before the final approval
    }
}
