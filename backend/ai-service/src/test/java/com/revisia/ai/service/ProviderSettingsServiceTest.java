package com.revisia.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.revisia.ai.config.AiProperties;
import com.revisia.ai.dto.ProviderSettingsRequest;
import com.revisia.ai.entity.AiProviderSettings;
import com.revisia.ai.repository.AiProviderSettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProviderSettingsServiceTest {

    private AiProperties properties;
    private AiProviderSettingsRepository repository;
    private ApiKeyCipher cipher;
    private ProviderSettingsService service;

    @BeforeEach
    void setUp() {
        properties = new AiProperties();
        properties.setProvider("openai");
        properties.getOpenai().setBaseUrl("https://api.openai.com/v1");
        properties.getOpenai().setModel("gpt-4o-mini");
        properties.getOpenai().setApiKey("env-key-7777");
        repository = mock(AiProviderSettingsRepository.class);
        cipher = new ApiKeyCipher(properties, "internal-secret");
        service = new ProviderSettingsService(repository, cipher, properties, new ObjectMapper());
        when(repository.findById(1)).thenReturn(Optional.empty());
    }

    @Test
    void environmentDefaultsToCloudWithEnvKey() {
        EffectiveProviderConfig config = service.current();

        assertThat(config.mode()).isEqualTo(ProviderMode.CLOUD);
        assertThat(config.displayName()).isEqualTo("openai");
        assertThat(config.apiKey()).isEqualTo("env-key-7777");
        assertThat(config.maxCourseChars()).isEqualTo(120000);
        assertThat(config.source()).isEqualTo("environment");
    }

    @Test
    void databaseCloudSettingsWinAndKeyIsDecrypted() {
        AiProviderSettings stored = new AiProviderSettings(
                1,
                ProviderMode.CLOUD,
                "https://api.groq.com/openai/v1",
                "llama-3.3-70b",
                cipher.encrypt("groq-key-9999"),
                UUID.randomUUID(),
                Instant.now(),
                Instant.now()
        );
        when(repository.findById(1)).thenReturn(Optional.of(stored));

        EffectiveProviderConfig config = service.current();

        assertThat(config.mode()).isEqualTo(ProviderMode.CLOUD);
        assertThat(config.displayName()).isEqualTo("cloud");
        assertThat(config.model()).isEqualTo("llama-3.3-70b");
        assertThat(config.apiKey()).isEqualTo("groq-key-9999");
        assertThat(config.source()).isEqualTo("database");
        assertThat(service.response().hasApiKey()).isTrue();
        assertThat(service.response().apiKeyLast4()).isEqualTo("9999");
    }

    @Test
    void detectsMissingModelInProviderList() {
        ObjectMapper mapper = new ObjectMapper();
        String body = "{\"data\":[{\"id\":\"gemini-3.8-flash\"},{\"id\":\"gemini-2.5-flash\"}]}";

        assertThat(ProviderSettingsService.modelOffered(body, "gemini-3.8-flash", mapper)).isTrue();
        assertThat(ProviderSettingsService.modelOffered(body, "gemini-2.0-flash", mapper)).isFalse();
        assertThat(ProviderSettingsService.availableModelIds(body, mapper))
                .containsExactly("gemini-3.8-flash", "gemini-2.5-flash");
    }

    @Test
    void updateEncryptsNewKeyAndKeepsExistingWhenBlank() {
        UUID userId = UUID.randomUUID();
        when(repository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.update(new ProviderSettingsRequest(
                ProviderMode.CLOUD, "https://api.openai.com/v1", "gpt-4o-mini", "sk-new-4242", false), userId);

        ArgumentCaptor<AiProviderSettings> captor = ArgumentCaptor.forClass(AiProviderSettings.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getApiKeyEncrypted()).isNotEqualTo("sk-new-4242");
        assertThat(cipher.decrypt(captor.getValue().getApiKeyEncrypted())).isEqualTo("sk-new-4242");
    }
}
