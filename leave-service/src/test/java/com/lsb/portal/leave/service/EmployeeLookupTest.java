package com.lsb.portal.leave.service;

import com.lsb.portal.leave.client.EmployeeClient;
import com.lsb.portal.leave.dto.EmployeeDto;
import com.lsb.portal.leave.dto.EmployeePage;
import com.lsb.portal.leave.exception.BadRequestException;
import feign.FeignException;
import feign.Request;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.springboot.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration;
import io.github.resilience4j.springboot.retry.autoconfigure.RetryAutoConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Topic 12: a small Spring context with ONLY EmployeeLookup + Resilience4j + AOP,
// so the real @Retry / @CircuitBreaker annotations run around a mocked Feign client.
@SpringBootTest(classes = EmployeeLookup.class, properties = {
        "resilience4j.retry.instances.employee-service.max-attempts=3",
        "resilience4j.retry.instances.employee-service.wait-duration=1ms",
        "resilience4j.retry.instances.employee-service.ignore-exceptions=feign.FeignException$NotFound,io.github.resilience4j.circuitbreaker.CallNotPermittedException",
        "resilience4j.circuitbreaker.instances.employee-service.sliding-window-size=4",
        "resilience4j.circuitbreaker.instances.employee-service.minimum-number-of-calls=4",
        "resilience4j.circuitbreaker.instances.employee-service.failure-rate-threshold=50",
        "resilience4j.circuitbreaker.instances.employee-service.wait-duration-in-open-state=1m",
        "resilience4j.circuitbreaker.instances.employee-service.ignore-exceptions=feign.FeignException$NotFound"
})
@ImportAutoConfiguration({AopAutoConfiguration.class, CircuitBreakerAutoConfiguration.class, RetryAutoConfiguration.class})
class EmployeeLookupTest {

    @MockitoBean
    EmployeeClient client;

    @Autowired
    EmployeeLookup lookup;

    @Autowired
    CircuitBreakerRegistry registry;

    @BeforeEach
    void resetCircuit() {
        registry.circuitBreaker("employee-service").reset();
    }

    static FeignException.NotFound notFound() {
        Request request = Request.create(Request.HttpMethod.GET, "http://employee-service/api/employees/me",
                Map.of(), null, StandardCharsets.UTF_8, null);
        return new FeignException.NotFound("404", request, null, Map.of());
    }

    @Test
    void employeeServiceUp_returnsTheEmployee() {
        when(client.me()).thenReturn(new EmployeeDto(2L, "Alice Smith", "alice@lsb.com", 1L));

        assertThat(lookup.me().fullName()).isEqualTo("Alice Smith");
    }

    @Test
    void all_readsEveryPage() {
        EmployeeDto a = new EmployeeDto(1L, "A", "a@lsb.com", null);
        EmployeeDto b = new EmployeeDto(2L, "B", "b@lsb.com", null);
        when(client.getEmployees(0, 200)).thenReturn(new EmployeePage(List.of(a), new EmployeePage.PageInfo(200, 0, 2, 2)));
        when(client.getEmployees(1, 200)).thenReturn(new EmployeePage(List.of(b), new EmployeePage.PageInfo(200, 1, 2, 2)));

        assertThat(lookup.all()).containsExactly(a, b);
    }

    @Test
    void employeeServiceDown_retriesThenFallsBack() {
        when(client.me()).thenThrow(new RuntimeException("Connection refused"));

        EmployeeDto result = lookup.me();

        assertThat(result.isKnown()).isFalse();          // fallback: EmployeeDto.unknown()
        verify(client, times(3)).me();                   // 3 attempts (retry)
    }

    @Test
    void manyFailures_openTheCircuit_andStopCallingEmployeeService() {
        when(client.getEmployee(2L)).thenThrow(new RuntimeException("Connection refused"));

        lookup.employee(2L);                            // 3 failed calls
        lookup.employee(2L);                            // 4th call fails → 4/4 failed → OPEN
        assertThat(registry.circuitBreaker("employee-service").getState()).isEqualTo(CircuitBreaker.State.OPEN);

        clearInvocations(client);
        assertThat(lookup.employee(2L).isKnown()).isFalse();   // answered by the fallback at once...
        verify(client, never()).getEmployee(2L);                 // ...without calling employee-service
    }

    @Test
    void notFound_isARealAnswer_notRetried_notHidden() {
        when(client.me()).thenThrow(notFound());

        assertThatThrownBy(() -> lookup.me()).isInstanceOf(BadRequestException.class);
        verify(client, times(1)).me();
        assertThat(registry.circuitBreaker("employee-service").getMetrics().getNumberOfFailedCalls()).isZero();
    }
}
