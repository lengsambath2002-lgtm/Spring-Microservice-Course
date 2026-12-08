package com.lsb.portal.approval.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// A kind of request approval-service handles, and the service that owns it.
// Before the FINAL approval, approval-service calls  GET http://<serviceName><checkPath>
// ({id} = the request id) with the approver's token: the owner re-checks its own rules there
// (leave balance, overtime monthly limit). 2xx = go on, 409 = refuse with that message.
// serviceName / checkPath are system data (seeded), HR only renames or switches a type off.
@Entity
@Table(name = "request_type")
@Getter
@Setter
@NoArgsConstructor
public class RequestType {

    @Id
    @Column(length = 40)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String serviceName;

    private String checkPath;

    private boolean active = true;

    public RequestType(String code, String name, String serviceName, String checkPath) {
        this.code = code;
        this.name = name;
        this.serviceName = serviceName;
        this.checkPath = checkPath;
    }
}
