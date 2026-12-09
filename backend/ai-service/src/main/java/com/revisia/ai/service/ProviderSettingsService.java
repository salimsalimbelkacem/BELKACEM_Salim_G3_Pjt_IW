package com.revisia.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.revisia.ai.config.AiProperties;
import com.revisia.ai.dto.LocalModelsResponse;
import com.revisia.ai.dto.ProviderSettingsRequest;
import com.revisia.ai.dto.ProviderSettingsResponse;
import com.revisia.ai.dto.ProviderTestResponse;
import com.revisia.ai.entity.AiProviderSettings;
import com.revisia.ai.exception.AiProviderException;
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
    private static final String DEFAULT_LOCAL_BASE_URL = "http://ollama:11434/v1";
    private static final String DEFAULT_LOCAL_MODEL = "qwen2.5:3b-instruct";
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
        AiProviderSettings entity = repository.findById(SETTINGS_ID).orElseGet(() -> {
            AiProviderSettings created = new AiProviderSettings(SETTINGS_ID, mode, baseUrl, model, null, updatedBy, now, now);
            return created;
        });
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
                case LOCAL -> testLocal(config, started);
                case CLOUD -> testCloud(config, started);
            };
        } catch (InvalidAiRequestException ex) {
            return failed(config, started, ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public LocalModelsResponse listLocalModels() {
        String baseUrl = localBaseUrl();
        String root = rootOf(baseUrl);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(root + "/api/tags"))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException ex) {
            throw new AiProviderException("Local model service unavailable", true, ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiProviderException("Local model request interrupted", true, ex);
        }
        if (response.statusCode() / 100 != 2) {
            throw new AiProviderException("Local model service returned HTTP " + response.statusCode(), response.statusCode() >= 500);
        }
        try {
            JsonNode models = objectMapper.readTree(response.body()).path("models");
            List<String> names = new ArrayList<>();
            if (models.isArray()) {
                for (JsonNode model : models) {
                    String name = model.path("name").asText(null);
                    if (name != null && !name.isBlank()) {
                        names.add(name);
                    }
                }
            }
            return new LocalModelsResponse(names);
        } catch (IOException ex) {
            throw new AiProviderException("Could not parse local model list", false, ex);
        }
    }

    private ProviderTestResponse testLocal(EffectiveProviderConfig config, long started) {
        try {
            LocalModelsResponse models = listLocalModelsFor(config.baseUrl());
            long latency = System.currentTimeMillis() - started;
            boolean installed = models.models().contains(config.model());
            String message = installed
                    ? "Service local joignable ; modèle installé."
                    : "Service local joignable, mais le modèle n’est pas encore téléchargé (à télécharger côté exploitation du service).";
            return new ProviderTestResponse(true, message, latency, config.displayName(), config.model());
        } catch (AiProviderException ex) {
            return failed(config, started, "Service local injoignable : " + ex.getMessage());
        }
    }

    private ProviderTestResponse testCloud(EffectiveProviderConfig config, long started) {
        if (config.apiKey() == null || config.apiKey().isBlank()) {
            return failed(config, started, "Aucune clé API configurée pour le mode cloud.");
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
                return new ProviderTestResponse(true, "Fournisseur cloud joignable.", latency, config.displayName(), config.model());
            }
            return failed(config, started, "Le fournisseur a répondu HTTP " + response.statusCode() + ". Vérifiez la clé API et l’URL.");
        } catch (IOException ex) {
            return failed(config, started, "Fournisseur cloud injoignable : " + ex.getMessage());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return failed(config, started, "Test interrompu.");
        }
    }

    private ProviderTestResponse failed(EffectiveProviderConfig config, long started, String message) {
        return new ProviderTestResponse(false, message, System.currentTimeMillis() - started, config.displayName(), config.model());
    }

    private LocalModelsResponse listLocalModelsFor(String baseUrl) {
        String root = rootOf(baseUrl);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(root + "/api/tags"))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new AiProviderException("Local model service returned HTTP " + response.statusCode(), response.statusCode() >= 500);
            }
            JsonNode models = objectMapper.readTree(response.body()).path("models");
            List<String> names = new ArrayList<>();
            if (models.isArray()) {
                for (JsonNode model : models) {
                    String name = model.path("name").asText(null);
                    if (name != null && !name.isBlank()) {
                        names.add(name);
                    }
                }
            }
            return new LocalModelsResponse(names);
        } catch (IOException ex) {
            throw new AiProviderException("Local model service unavailable", true, ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AiProviderException("Local model request interrupted", true, ex);
        }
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
        String baseUrl = properties.getOpenai().getBaseUrl();
        String model = properties.getOpenai().getModel();
        String apiKey = mode == ProviderMode.CLOUD ? properties.getOpenai().getApiKey() : "";
        return build(mode, baseUrl, model, apiKey, "environment");
    }

    private EffectiveProviderConfig fromRequest(ProviderSettingsRequest request) {
        ProviderMode mode = request.mode() == null ? current().mode() : request.mode();
        String baseUrl = defaultBaseUrl(mode, request.baseUrl());
        String model = defaultModel(mode, request.model());
        String apiKey = "";
        if (mode == ProviderMode.CLOUD) {
            if (request.apiKey() != null && !request.apiKey().isBlank()) {
                apiKey = request.apiKey().trim();
            } else {
                apiKey = current().apiKey();
            }
        }
        if (mode != ProviderMode.MOCK) {
            validateBaseUrl(baseUrl);
        }
        return build(mode, baseUrl, model, apiKey, "request");
    }

    private EffectiveProviderConfig build(ProviderMode mode, String baseUrl, String model, String apiKey, String source) {
        int maxChars = mode == ProviderMode.LOCAL
                ? Math.min(properties.getMaxCourseChars(), properties.getLocalMaxCourseChars())
                : properties.getMaxCourseChars();
        return new EffectiveProviderConfig(
                mode,
                baseUrl,
                model,
                apiKey == null ? "" : apiKey,
                displayName(mode, baseUrl),
                maxChars,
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

    private String localBaseUrl() {
        EffectiveProviderConfig current = current();
        if (current.mode() == ProviderMode.LOCAL) {
            return current.baseUrl();
        }
        String envBase = properties.getOpenai().getBaseUrl();
        if (envBase != null && (envBase.contains("11434") || envBase.contains("ollama"))) {
            return envBase;
        }
        return DEFAULT_LOCAL_BASE_URL;
    }

    private String defaultBaseUrl(ProviderMode mode, String candidate) {
        if (candidate != null && !candidate.isBlank()) {
            return candidate.trim();
        }
        return switch (mode) {
            case LOCAL -> DEFAULT_LOCAL_BASE_URL;
            case CLOUD -> DEFAULT_CLOUD_BASE_URL;
            case MOCK -> properties.getOpenai().getBaseUrl();
        };
    }

    private String defaultModel(ProviderMode mode, String candidate) {
        if (candidate != null && !candidate.isBlank()) {
            return candidate.trim();
        }
        return switch (mode) {
            case LOCAL -> DEFAULT_LOCAL_MODEL;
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
        return switch (provider.trim().toLowerCase()) {
            case "mock" -> ProviderMode.MOCK;
            case "local", "ollama" -> ProviderMode.LOCAL;
            default -> ProviderMode.CLOUD;
        };
    }

    private String displayName(ProviderMode mode, String baseUrl) {
        return switch (mode) {
            case LOCAL -> "local";
            case MOCK -> "mock";
            case CLOUD -> baseUrl != null && baseUrl.contains("api.openai.com") ? "openai" : "cloud";
        };
    }

    private String rootOf(String baseUrl) {
        String trimmed = stripTrailingSlash(baseUrl);
        if (trimmed.endsWith("/v1")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return stripTrailingSlash(trimmed);
    }

    private String stripTrailingSlash(String value) {
        String result = value == null ? "" : value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
