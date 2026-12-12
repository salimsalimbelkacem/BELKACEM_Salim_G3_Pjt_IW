package com.revisia.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.revisia.ai.config.AiProperties;
import com.revisia.ai.dto.ProviderSettingsRequest;
import com.revisia.ai.dto.ProviderSettingsResponse;
import com.revisia.ai.dto.ProviderTestResponse;
import com.revisia.ai.entity.AiProviderSettings;
import com.revisia.ai.exception.InvalidAiRequestException;
import com.revisia.ai.repository.AiProviderSettingsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ProviderSettingsService {

    private static final Logger log = LoggerFactory.getLogger(ProviderSettingsService.class);
    private static final String DEFAULT_CLOUD_BASE_URL = "https://api.openai.com/v1";
    private static final String DEFAULT_CLOUD_MODEL = "gpt-4o-mini";
    private static final int SETTINGS_ID = 1;

    private final AiProviderSettingsRepository repository;
    private final ApiKeyCipher cipher;
    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public ProviderSettingsService(
            AiProviderSettingsRepository repository,
            ApiKeyCipher cipher,
            AiProperties properties,
            ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.cipher = cipher;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Transactional(readOnly = true)
    public EffectiveProviderConfig current() {
        Optional<AiProviderSettings> stored = repository.findById(SETTINGS_ID);
        if (stored.isPresent()) {
            return fromEntity(stored.get());
        }
        return fromEnvironment();
    }

    @Transactional(readOnly = true)
    public ProviderSettingsResponse response() {
        EffectiveProviderConfig config = current();
        String key = config.apiKey();
        return new ProviderSettingsResponse(
                config.mode(),
                config.baseUrl(),
                config.model(),
                key != null && !key.isBlank(),
                ApiKeyCipher.last4(key),
                config.source(),
                properties.isFallbackToMock()
        );
    }

    @Transactional
    public ProviderSettingsResponse update(ProviderSettingsRequest request, UUID updatedBy) {
        if (request == null || request.mode() == null) {
            throw new InvalidAiRequestException("Le mode du fournisseur est requis");
        }
        ProviderMode mode = request.mode();
        String baseUrl = defaultBaseUrl(mode, request.baseUrl());
        String model = defaultModel(mode, request.model());
        if (mode != ProviderMode.MOCK) {
            validateBaseUrl(baseUrl);
            if (model == null || model.isBlank()) {
                throw new InvalidAiRequestException("Le nom du modèle est requis");
            }
        }

        Instant now = Instant.now();
        AiProviderSettings entity = repository.findById(SETTINGS_ID).orElseGet(() ->
                new AiProviderSettings(SETTINGS_ID, mode, baseUrl, model, null, updatedBy, now, now));
        entity.setMode(mode);
        entity.setBaseUrl(baseUrl);
        entity.setModel(model);
        if (Boolean.TRUE.equals(request.clearApiKey())) {
            entity.setApiKeyEncrypted(null);
        } else if (request.apiKey() != null && !request.apiKey().isBlank()) {
            entity.setApiKeyEncrypted(cipher.encrypt(request.apiKey().trim()));
        }
        entity.setUpdatedBy(updatedBy);
        entity.setUpdatedAt(now);
        repository.save(entity);
        return response();
    }

    @Transactional
    public ProviderSettingsResponse clearApiKey(UUID updatedBy) {
        repository.findById(SETTINGS_ID).ifPresent(entity -> {
            entity.setApiKeyEncrypted(null);
            entity.setUpdatedBy(updatedBy);
            entity.setUpdatedAt(Instant.now());
            repository.save(entity);
        });
        return response();
    }

    public ProviderTestResponse test(ProviderSettingsRequest request) {
        EffectiveProviderConfig config = request == null ? current() : fromRequest(request);
        long started = System.currentTimeMillis();
        try {
            return switch (config.mode()) {
                case MOCK -> new ProviderTestResponse(
                        true, "Mode hors-ligne (mock) : aucune connexion requise.", 0L, "mock", config.model());
                case CLOUD -> testCloud(config, started);
            };
        } catch (InvalidAiRequestException ex) {
            return failed(config, started, ex.getMessage());
        }
    }

    private ProviderTestResponse testCloud(EffectiveProviderConfig config, long started) {
        if (config.apiKey() == null || config.apiKey().isBlank()) {
            return failed(config, started, "Aucune clé API configurée : saisissez votre clé dans l’écran Moteur IA.");
        }
        try {
            String base = stripTrailingSlash(config.baseUrl());
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(base + "/models"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + config.apiKey())
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            long latency = System.currentTimeMillis() - started;
            if (response.statusCode() / 100 == 2) {
                if (!modelOffered(response.body(), config.model(), objectMapper)) {
                    String available = String.join(", ", availableModelIds(response.body(), objectMapper).subList(0, Math.min(8, availableModelIds(response.body(), objectMapper).size())));
                    return failed(config, started, "Le modèle « " + config.model() + " » n’est pas proposé par ce fournisseur. Exemples disponibles : " + available + ".");
                }
                return new ProviderTestResponse(true, "Fournisseur cloud joignable et modèle disponible.", latency, config.displayName(), config.model());
            }
            return failed(config, started, "Le fournisseur a répondu HTTP " + response.statusCode() + ". Vérifiez la clé API et l’URL.");
        } catch (IOException ex) {
            return failed(config, started, "Fournisseur cloud injoignable : " + ex.getMessage());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return failed(config, started, "Test interrompu.");
        }
    }

    static boolean modelOffered(String responseBody, String model, ObjectMapper mapper) {
        List<String> available = availableModelIds(responseBody, mapper);
        return available.isEmpty() || available.contains(model);
    }

    static List<String> availableModelIds(String responseBody, ObjectMapper mapper) {
        try {
            JsonNode data = mapper.readTree(responseBody).path("data");
            if (!data.isArray()) {
                return List.of();
            }
            List<String> ids = new ArrayList<>();
            for (JsonNode entry : data) {
                String id = entry.path("id").asText(null);
                if (id != null && !id.isBlank()) {
                    ids.add(id);
                }
            }
            return ids;
        } catch (Exception ex) {
            return List.of();
        }
    }

    private ProviderTestResponse failed(EffectiveProviderConfig config, long started, String message) {
        return new ProviderTestResponse(false, message, System.currentTimeMillis() - started, config.displayName(), config.model());
    }

    private EffectiveProviderConfig fromEntity(AiProviderSettings entity) {
        ProviderMode mode = entity.getMode() == null ? ProviderMode.MOCK : entity.getMode();
        String baseUrl = defaultBaseUrl(mode, entity.getBaseUrl());
        String model = defaultModel(mode, entity.getModel());
        String apiKey = "";
        if (mode == ProviderMode.CLOUD) {
            apiKey = decryptedKey(entity);
            if (apiKey == null || apiKey.isBlank()) {
                apiKey = properties.getOpenai().getApiKey();
            }
        }
        return build(mode, baseUrl, model, apiKey, "database");
    }

    private EffectiveProviderConfig fromEnvironment() {
        ProviderMode mode = modeFromProperty(properties.getProvider());
        String apiKey = mode == ProviderMode.CLOUD ? properties.getOpenai().getApiKey() : "";
        return build(mode, properties.getOpenai().getBaseUrl(), properties.getOpenai().getModel(), apiKey, "environment");
    }

    private EffectiveProviderConfig fromRequest(ProviderSettingsRequest request) {
        ProviderMode mode = request.mode() == null ? current().mode() : request.mode();
        String baseUrl = defaultBaseUrl(mode, request.baseUrl());
        String model = defaultModel(mode, request.model());
        String apiKey = "";
        if (mode == ProviderMode.CLOUD) {
            apiKey = request.apiKey() != null && !request.apiKey().isBlank()
                    ? request.apiKey().trim()
                    : current().apiKey();
        }
        if (mode != ProviderMode.MOCK) {
            validateBaseUrl(baseUrl);
        }
        return build(mode, baseUrl, model, apiKey, "request");
    }

    private EffectiveProviderConfig build(ProviderMode mode, String baseUrl, String model, String apiKey, String source) {
        return new EffectiveProviderConfig(
                mode,
                baseUrl,
                model,
                apiKey == null ? "" : apiKey,
                displayName(mode, baseUrl),
                properties.getMaxCourseChars(),
                source
        );
    }

    private String decryptedKey(AiProviderSettings entity) {
        try {
            return cipher.decrypt(entity.getApiKeyEncrypted());
        } catch (RuntimeException ex) {
            log.warn("Stored API key could not be decrypted; treating as absent: {}", ex.getMessage());
            return null;
        }
    }

    private String defaultBaseUrl(ProviderMode mode, String candidate) {
        if (candidate != null && !candidate.isBlank()) {
            return candidate.trim();
        }
        return switch (mode) {
            case CLOUD -> DEFAULT_CLOUD_BASE_URL;
            case MOCK -> properties.getOpenai().getBaseUrl();
        };
    }

    private String defaultModel(ProviderMode mode, String candidate) {
        if (candidate != null && !candidate.isBlank()) {
            return candidate.trim();
        }
        return switch (mode) {
            case CLOUD -> DEFAULT_CLOUD_MODEL;
            case MOCK -> properties.getMock().getModelName();
        };
    }

    private void validateBaseUrl(String baseUrl) {
        try {
            URI uri = URI.create(baseUrl);
            if (!"http".equals(uri.getScheme()) && !"https".equals(uri.getScheme())) {
                throw new InvalidAiRequestException("L’URL du fournisseur doit commencer par http:// ou https://");
            }
        } catch (IllegalArgumentException ex) {
            throw new InvalidAiRequestException("URL du fournisseur invalide");
        }
    }

    private ProviderMode modeFromProperty(String provider) {
        if (provider == null) {
            return ProviderMode.CLOUD;
        }
        return "mock".equalsIgnoreCase(provider.trim()) ? ProviderMode.MOCK : ProviderMode.CLOUD;
    }

    private String displayName(ProviderMode mode, String baseUrl) {
        return switch (mode) {
            case MOCK -> "mock";
            case CLOUD -> baseUrl != null && baseUrl.contains("api.openai.com") ? "openai" : "cloud";
        };
    }

    private String stripTrailingSlash(String value) {
        String result = value == null ? "" : value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
