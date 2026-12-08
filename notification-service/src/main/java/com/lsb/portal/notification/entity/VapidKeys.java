package com.lsb.portal.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

// The server's web push key pair (VAPID, RFC 8292), made on the first start: no key in any config file.
// The public key goes to browsers; the private key never leaves this table.
@Entity
@Table(name = "vapid_keys")
@Getter
@NoArgsConstructor
public class VapidKeys {

    public static final long ID = 1L;

    @Id
    private Long id = ID;

    @Column(nullable = false, length = 120)
    private String publicKey;         // base64url, uncompressed P-256 point (65 bytes)

    @Column(nullable = false, length = 80)
    private String privateKey;        // base64url, the 32-byte scalar

    public VapidKeys(String publicKey, String privateKey) {
        this.publicKey = publicKey;
        this.privateKey = privateKey;
    }
}
