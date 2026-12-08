package com.lsb.portal.approval.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// PUT /api/approvals/types/{code}: HR adds a request type or changes one.
// serviceName = the Eureka name of the service that owns these requests (it creates the approvals);
// checkPath = what approval-service calls on it before the final approval ({id} = the request id), or empty.
// Both are restricted to a plain service name and an /api/ path: they are called with the approver's token.
public record RequestTypeRequest(
        @NotBlank @Size(max = 100) String name,
        Boolean active,
        @Pattern(regexp = "[a-z][a-z0-9-]{1,59}", message = "a service name like leave-service") String serviceName,
        @Size(max = 200)
        @Pattern(regexp = "(/api/[A-Za-z0-9/_-]*\\{id}[A-Za-z0-9/_-]*)?", message = "empty, or an /api/ path containing {id}")
        String checkPath
) {
}
