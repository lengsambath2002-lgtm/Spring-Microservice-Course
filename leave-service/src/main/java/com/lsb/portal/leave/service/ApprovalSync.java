package com.lsb.portal.leave.service;

import com.lsb.portal.leave.dto.ApprovalSnapshot;
import com.lsb.portal.leave.dto.LeaveResponse;
import com.lsb.portal.leave.entity.LeaveHistory;
import com.lsb.portal.leave.entity.LeaveRequest;
import com.lsb.portal.leave.entity.LeaveStatus;
import com.lsb.portal.leave.messaging.LeaveDecidedEvent;
import com.lsb.portal.leave.messaging.LeaveEventPublisher;
import com.lsb.portal.leave.messaging.LeaveRequestedEvent;
import com.lsb.portal.leave.repository.LeaveHistoryRepository;
import com.lsb.portal.leave.repository.LeaveRequestRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

// Copies an approval from approval-service onto its leave request, writes the history and sends the
// notifications. Called with the answer of our own approve / reject, and by the approval.leave listener:
// both may carry the same change, so only the one that really changes the row writes and notifies
// (optimistic locking on LeaveRequest.version settles a race between the two).
@Slf4j
@Component
public class ApprovalSync {

    private static final int ATTEMPTS = 3;

    private final LeaveRequestRepository repository;
    private final LeaveHistoryRepository history;
    private final LeaveEventPublisher events;
    private final TransactionTemplate newTransaction;

    public ApprovalSync(LeaveRequestRepository repository, LeaveHistoryRepository history, LeaveEventPublisher events,
                        PlatformTransactionManager transactions) {
        this.repository = repository;
        this.history = history;
        this.events = events;
        this.newTransaction = new TransactionTemplate(transactions);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    // In its own transaction, retried when someone else changed the row at the same time.
    // Empty when the leave does not exist (e.g. an event for a request that was rolled back).
    public Optional<LeaveResponse> apply(Long leaveId, ApprovalSnapshot approval) {
        for (int attempt = 1; ; attempt++) {
            try {
                return Optional.ofNullable(newTransaction.execute(status -> repository.findById(leaveId)
                        .map(leave -> {
                            applyTo(leave, approval);
                            repository.saveAndFlush(leave);
                            return LeaveResponse.from(leave);
                        })
                        .orElse(null)));
            } catch (OptimisticLockingFailureException ex) {
                if (attempt >= ATTEMPTS) {
                    throw ex;
                }
                log.debug("Leave {} changed meanwhile, copying approval {} again", leaveId, approval.id());
            }
        }
    }

    // Inside the caller's transaction (a new leave, or one whose approval is started late)
    public boolean applyTo(LeaveRequest leave, ApprovalSnapshot approval) {
        LeaveStatus before = leave.getStatus();
        int decisionsBefore = leave.getApprovals().size();
        Long approverBefore = leave.getCurrentApproverId();
        boolean hrBefore = leave.isAwaitingHr();
        if (!leave.applyApproval(approval)) {
            return false;
        }
        List<ApprovalSnapshot.Decision> decisions = approval.decisions() == null ? List.of() : approval.decisions();
        if (decisions.size() > decisionsBefore) {
            ApprovalSnapshot.Decision last = decisions.getLast();
            String action = last.level() == 0
                    ? last.decision() + "_BY_HR"
                    : last.decision() + "_LEVEL_" + last.level();
            history.save(new LeaveHistory(leave.getId(), before, leave.getStatus(), action, last.approverUsername(),
                    last.note()));
        } else if (leave.getStatus() == LeaveStatus.CANCELLED && before != LeaveStatus.CANCELLED) {
            history.save(new LeaveHistory(leave.getId(), before, leave.getStatus(), "CANCELLED", null, null));
        }

        if (!leave.isPending()) {
            events.leaveDecided(new LeaveDecidedEvent(leave.getId(), leave.getEmployeeId(), leave.getEmployeeEmail(),
                    leave.getStatus().name(), leave.getApproverId(), leave.getDecidedAt()));
        } else if (leave.getCurrentApproverId() != null
                && (!Objects.equals(approverBefore, leave.getCurrentApproverId()) || hrBefore != leave.isAwaitingHr())) {
            // the next approver's turn: tell them
            events.leaveRequested(new LeaveRequestedEvent(leave.getId(), leave.getEmployeeId(), leave.getEmployeeName(),
                    leave.getCurrentApproverId(), approval.currentApproverEmail(), leave.getStartDate(),
                    leave.getEndDate(), leave.getLeaveTypeCode()));
        }
        return true;
    }
}
