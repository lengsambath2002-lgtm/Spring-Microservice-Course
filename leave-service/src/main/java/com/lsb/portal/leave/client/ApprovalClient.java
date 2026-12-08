package com.lsb.portal.leave.client;

import com.lsb.portal.leave.dto.ApprovalSnapshot;
import com.lsb.portal.leave.dto.CreateApprovalRequest;
import com.lsb.portal.leave.dto.DecisionRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

// approval-service owns approval lines and the approve / reject workflow. The user's token is relayed.
@FeignClient(name = "approval-service", contextId = "approvalClient", path = "/api/approvals")
public interface ApprovalClient {

    @PostMapping
    ApprovalSnapshot create(@RequestBody CreateApprovalRequest request);

    @PutMapping("/{id}/approve")
    ApprovalSnapshot approve(@PathVariable("id") Long id, @RequestBody DecisionRequest body);

    @PutMapping("/{id}/reject")
    ApprovalSnapshot reject(@PathVariable("id") Long id, @RequestBody DecisionRequest body);

    @PutMapping("/{id}/cancel")
    ApprovalSnapshot cancel(@PathVariable("id") Long id);
}
