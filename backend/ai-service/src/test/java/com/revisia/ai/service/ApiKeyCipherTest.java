package com.revisia.ai.service;

import com.revisia.ai.config.AiProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApiKeyCipherTest {

    @Test
    void roundTripsAndMasksKeys() {
        ApiKeyCipher cipher = cipherWithSecret("master-secret");

        String encrypted = cipher.encrypt("sk-test-12345678");

        assertThat(encrypted).isNotBlank().isNotEqualTo("sk-test-12345678");
        assertThat(cipher.decrypt(encrypted)).isEqualTo("sk-test-12345678");
        assertThat(ApiKeyCipher.last4("sk-test-12345678")).isEqualTo("5678");
        assertThat(cipher.encrypt("   ")).isNull();
    }

    @Test
    void rejectsCiphertextProducedWithAnotherMasterSecret() {
        String encrypted = cipherWithSecret("master-one").encrypt("sk-test");
        ApiKeyCipher other = cipherWithSecret("master-two");

        assertThatThrownBy(() -> other.decrypt(encrypted))
                .isInstanceOf(IllegalStateException.class);
    }

    private ApiKeyCipher cipherWithSecret(String secret) {
        AiProperties properties = new AiProperties();
        properties.getSettings().setSecret(secret);
        return new ApiKeyCipher(properties, "internal-secret");
    }
}
