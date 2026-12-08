package com.lsb.portal.overtime.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

// Audit trail of a request (bizweb OvertimeHistory): every status change and every time change by HR
@Entity
@Table(name = "overtime_history")
@Getter
@Setter
@NoArgsConstructor
public class OvertimeHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long requestId;

    @Enumerated(EnumType.STRING)
    private OvertimeStatus fromStatus;

    @Enumerated(EnumType.STRING)
    private OvertimeStatus toStatus;

    @Column(nullable = false)
    private String action;

    private String actor;

    @Column(length = 1000)
    private String note;

    @CreationTimestamp
    private Instant at;

    public OvertimeHistory(Long requestId, OvertimeStatus from, OvertimeStatus to, String action, String actor, String note) {
        this.requestId = requestId;
        this.fromStatus = from;
        this.toStatus = to;
        this.action = action;
        this.actor = actor;
        this.note = note;
    }
}
