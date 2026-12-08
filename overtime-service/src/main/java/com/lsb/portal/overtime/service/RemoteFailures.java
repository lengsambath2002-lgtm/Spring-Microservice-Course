package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.exception.ServiceUnavailableException;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;

// Shared by the lookups: a 401/403 from the other service is passed on, anything else becomes a clear 503
@Slf4j
final class RemoteFailures {

    private RemoteFailures() {
    }

    static RuntimeException unavailable(String service, Throwable ex) {
        if (ex instanceof FeignException.Unauthorized || ex instanceof FeignException.Forbidden) {
            return (FeignException) ex;
        }
        log.warn("{} unavailable: {}", service, ex.toString());
        return new ServiceUnavailableException(service + " is unavailable, try again later");
    }
}
