package com.lsb.portal.notification.service;

import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;

import static com.lsb.portal.notification.service.WebPushCrypto.b64;
import static com.lsb.portal.notification.service.WebPushCrypto.unb64;
import static org.assertj.core.api.Assertions.assertThat;

class WebPushCryptoTest {

    // RFC 8291, Appendix A
    static final String PLAINTEXT = "When I grow up, I want to be a watermelon";
    static final String AS_PRIVATE = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
    static final String AS_PUBLIC = "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    static final String UA_PRIVATE = "q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94";
    static final String UA_PUBLIC = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    static final String SALT = "DGv6ra1nlYgDCS1FRnbzlw";
    static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";
    static final String RFC_BODY = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN";

    @Test
    void encryptsExactlyLikeTheRfcExample() throws Exception {
        KeyPair as = new KeyPair(WebPushCrypto.publicKey(unb64(AS_PUBLIC)), WebPushCrypto.privateKey(unb64(AS_PRIVATE)));
        byte[] body = WebPushCrypto.encrypt(PLAINTEXT.getBytes(StandardCharsets.US_ASCII), unb64(UA_PUBLIC), unb64(AUTH), as, unb64(SALT));
        assertThat(b64(body)).isEqualTo(RFC_BODY);
    }

    @Test
    void theBrowserCanDecryptAFreshMessage() throws Exception {
        KeyPair browser = WebPushCrypto.newKeyPair();
        byte[] uaPublic = WebPushCrypto.encode((ECPublicKey) browser.getPublic());
        byte[] auth = new byte[16];
        Arrays.fill(auth, (byte) 7);
        byte[] body = WebPushCrypto.encrypt("{\"title\":\"Hi 👋\"}".getBytes(StandardCharsets.UTF_8), uaPublic, auth);

        assertThat(new String(decrypt(body, browser, auth), StandardCharsets.UTF_8)).isEqualTo("{\"title\":\"Hi 👋\"}");
    }

    @Test
    void keysSurviveEncoding() throws Exception {
        KeyPair kp = WebPushCrypto.newKeyPair();
        byte[] pub = WebPushCrypto.encode((ECPublicKey) kp.getPublic());
        byte[] priv = WebPushCrypto.encode((ECPrivateKey) kp.getPrivate());
        assertThat(pub).hasSize(65).startsWith((byte) 4);
        assertThat(priv).hasSize(32);
        assertThat(WebPushCrypto.publicKey(pub)).isEqualTo(kp.getPublic());
        assertThat(WebPushCrypto.privateKey(priv).getS()).isEqualTo(((ECPrivateKey) kp.getPrivate()).getS());
    }

    @Test
    void vapidJwtIsSignedWithTheServerKey() throws Exception {
        KeyPair kp = WebPushCrypto.newKeyPair();
        byte[] pub = WebPushCrypto.encode((ECPublicKey) kp.getPublic());
        String header = WebPushCrypto.vapidHeader("https://fcm.googleapis.com", "mailto:hr@company.local", 1_900_000_000L,
                (ECPrivateKey) kp.getPrivate(), pub);

        assertThat(header).startsWith("vapid t=").endsWith(", k=" + b64(pub));
        String jwt = header.substring("vapid t=".length(), header.indexOf(", k="));
        String[] parts = jwt.split("\\.");
        assertThat(new String(unb64(parts[1]), StandardCharsets.UTF_8))
                .isEqualTo("{\"aud\":\"https://fcm.googleapis.com\",\"exp\":1900000000,\"sub\":\"mailto:hr@company.local\"}");
        Signature verify = Signature.getInstance("SHA256withECDSAinP1363Format");
        verify.initVerify(kp.getPublic());
        verify.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(unb64(parts[2])).hasSize(64);
        assertThat(verify.verify(unb64(parts[2]))).isTrue();
    }

    // What the browser does (RFC 8291 §3.4, receiver side)
    static byte[] decrypt(byte[] body, KeyPair ua, byte[] auth) throws Exception {
        ByteBuffer in = ByteBuffer.wrap(body);
        byte[] salt = new byte[16];
        in.get(salt);
        in.getInt();
        byte[] asPublic = new byte[in.get()];
        in.get(asPublic);
        byte[] ciphertext = new byte[in.remaining()];
        in.get(ciphertext);

        KeyAgreement ka = KeyAgreement.getInstance("ECDH");
        ka.init(ua.getPrivate());
        ka.doPhase(WebPushCrypto.publicKey(asPublic), true);
        byte[] uaPublic = WebPushCrypto.encode((ECPublicKey) ua.getPublic());
        byte[] keyInfo = WebPushCrypto.concat("WebPush: info".getBytes(StandardCharsets.US_ASCII), new byte[]{0}, uaPublic, asPublic);
        byte[] ikm = WebPushCrypto.expand(WebPushCrypto.hmac(auth, ka.generateSecret()), keyInfo, 32);
        byte[] prk = WebPushCrypto.hmac(salt, ikm);
        byte[] cek = WebPushCrypto.expand(prk, "Content-Encoding: aes128gcm\0".getBytes(StandardCharsets.US_ASCII), 16);
        byte[] nonce = WebPushCrypto.expand(prk, "Content-Encoding: nonce\0".getBytes(StandardCharsets.US_ASCII), 12);
        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] record = aes.doFinal(ciphertext);
        assertThat(record[record.length - 1]).isEqualTo((byte) 2);
        return Arrays.copyOf(record, record.length - 1);
    }
}
