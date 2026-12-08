package com.lsb.portal.notification.service;

import com.lsb.portal.notification.entity.VapidKeys;
import com.lsb.portal.notification.repository.VapidKeysRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;

// The VAPID key pair: read from the database, made on first use.
@Slf4j
@Component
@RequiredArgsConstructor
public class VapidKeyStore {

    public record Keys(byte[] publicKey, ECPrivateKey privateKey) {
        public String publicKeyBase64() {
            return WebPushCrypto.b64(publicKey);
        }
    }

    private final VapidKeysRepository repository;
    private volatile Keys keys;

    public Keys keys() {
        Keys k = keys;
        if (k == null) {
            synchronized (this) {
                if (keys == null) {
                    keys = load();
                }
                k = keys;
            }
        }
        return k;
    }

    private Keys load() {
        try {
            VapidKeys stored = repository.findById(VapidKeys.ID).orElse(null);
            if (stored == null) {
                KeyPair kp = WebPushCrypto.newKeyPair();
                stored = new VapidKeys(WebPushCrypto.b64(WebPushCrypto.encode((ECPublicKey) kp.getPublic())),
                        WebPushCrypto.b64(WebPushCrypto.encode((ECPrivateKey) kp.getPrivate())));
                try {
                    stored = repository.save(stored);
                    log.info("Created the web push (VAPID) key pair");
                } catch (DataIntegrityViolationException ex) {
                    stored = repository.findById(VapidKeys.ID).orElseThrow();   // another instance made it first
                }
            }
            return new Keys(WebPushCrypto.unb64(stored.getPublicKey()),
                    WebPushCrypto.privateKey(WebPushCrypto.unb64(stored.getPrivateKey())));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Web push keys unusable", ex);
        }
    }
}
