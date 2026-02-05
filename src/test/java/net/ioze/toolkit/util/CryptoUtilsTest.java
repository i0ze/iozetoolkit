package net.ioze.toolkit.util;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class CryptoUtilsTest {

    @Test
    void hashAndCheck() {
        String password = "mySecretPassword";
        String hash = CryptoUtils.hashPassword(password);

        assertThat(hash).isNotNull().isNotEqualTo(password);
        assertThat(CryptoUtils.verifyPassword(password, hash)).isTrue();
        assertThat(CryptoUtils.verifyPassword("wrongPassword", hash)).isFalse();
    }
}
