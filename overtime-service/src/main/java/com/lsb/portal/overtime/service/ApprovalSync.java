package com.lsb.portal.overtime.service;

import com.lsb.portal.overtime.dto.ApprovalSnapshot;
import com.lsb.portal.overtime.dto.OvertimeResponse;
import com.lsb.portal.overtime.entity.OvertimeHistory;
import com.lsb.portal.overtime.entity.OvertimeRequest;
import com.lsb.portal.overtime.entity.OvertimeStatus;
import com.lsb.portal.overtime.repository.OvertimeHistoryRepository;
import com.lsb.portal.overtime.repository.OvertimeRequestRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;

// Copies an approval from approval-service onto its overtime request and writes the history.
// Called with the answer of our own approve / reject and by the approval.overtime listener; only the one
// that really changes the row writes (optimistic locking on OvertimeRequest.version settles a race).
@Slf4j
@Component
public class ApprovalSync {

    private static final int ATTEMPTS = 3;

    private final OvertimeRequestRepository repository;
    private final OvertimeHistoryRepository history;
    private final TransactionTemplate newTransaction;

    public ApprovalSync(OvertimeRequestRepository repository, OvertimeHistoryRepository history,
                        PlatformTransactionManager transactions) {
        this.repository = repository;
        this.history = history;
        this.newTransaction = new TransactionTemplate(transactions);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public Optional<OvertimeResponse> apply(Long requestId, ApprovalSnapshot approval) {
        for (int attempt = 1; ; attempt++) {
            try {
                return Optional.ofNullable(newTransaction.execute(status -> repository.findById(requestId)
                        .map(ot -> {
                            applyTo(ot, approval);
                            repository.saveAndFlush(ot);
                            return OvertimeResponse.from(ot);
                        })
                        .orElse(null)));
            } catch (OptimisticLockingFailureException ex) {
                if (attempt >= ATTEMPTS) {
                    throw ex;
                }
                log.debug("Overtime {} changed meanwhile, copying approval {} again", requestId, approval.id());
            }
        }
    }

    public boolean applyTo(OvertimeRequest ot, ApprovalSnapshot approval) {
        OvertimeStatus before = ot.getStatus();
        int decisionsBefore = ot.getApprovals().size();
        if (!ot.applyApproval(approval)) {
            return false;
        }
        List<ApprovalSnapshot.Decision> decisions = approval.decisions();
        if (decisions.size() > decisionsBefore) {
            ApprovalSnapshot.Decision last = decisions.getLast();
            String action = last.level() == 0 ? last.decision() + "_BY_HR" : last.decision() + "_LEVEL_" + last.level();
            history.save(new OvertimeHistory(ot.getId(), before, ot.getStatus(), action, last.approverUsername(), last.note()));
        } else if (ot.getStatus() == OvertimeStatus.CANCELLED && before != OvertimeStatus.CANCELLED) {
            history.save(new OvertimeHistory(ot.getId(), before, ot.getStatus(), "CANCELLED", null, null));
        }
        return true;
    }
}
