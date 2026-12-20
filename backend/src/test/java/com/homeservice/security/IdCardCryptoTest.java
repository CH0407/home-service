package com.homeservice.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdCardCryptoTest {

    private final IdCardCrypto crypto = new IdCardCrypto("unit-test-id-card-key-1234567890");

    @Test
    void encryptsWithRandomIvAndDecryptsBack() {
        String plain = "110101199001011234";
        String first = crypto.encrypt(plain);
        String second = crypto.encrypt(plain);

        assertThat(first).startsWith(IdCardCrypto.PREFIX).doesNotContain(plain);
        assertThat(second).isNotEqualTo(first);
        assertThat(crypto.decrypt(first)).isEqualTo(plain);
        assertThat(crypto.decrypt(second)).isEqualTo(plain);
        assertThat(crypto.encrypt(first)).isEqualTo(first);
    }

    @Test
    void keepsLegacyPlaintextReadable() {
        assertThat(crypto.isEncrypted("110101199001011234")).isFalse();
        assertThat(crypto.decrypt("110101199001011234")).isEqualTo("110101199001011234");
    }

    @Test
    void rejectsTamperedCiphertext() {
        String encrypted = crypto.encrypt("110101199001011234");
        String tampered = encrypted.substring(0, encrypted.length() - 2) + "AA";

        assertThatThrownBy(() -> crypto.decrypt(tampered))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("解密失败");
    }
}
