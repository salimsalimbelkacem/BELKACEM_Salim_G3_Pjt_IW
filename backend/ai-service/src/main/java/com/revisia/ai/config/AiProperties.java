package com.revisia.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {

    private String provider = "local";
    private boolean fallbackToMock = true;
    private int maxCourseChars = 120000;
    private int localMaxCourseChars = 16000;
    private OpenAi openai = new OpenAi();
    private Retry retry = new Retry();
    private Mock mock = new Mock();
    private Grpc grpc = new Grpc();
    private Sse sse = new Sse();
    private Settings settings = new Settings();

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public boolean isFallbackToMock() {
        return fallbackToMock;
    }

    public void setFallbackToMock(boolean fallbackToMock) {
        this.fallbackToMock = fallbackToMock;
    }

    public int getMaxCourseChars() {
        return maxCourseChars;
    }

    public void setMaxCourseChars(int maxCourseChars) {
        this.maxCourseChars = maxCourseChars;
    }

    public int getLocalMaxCourseChars() {
        return localMaxCourseChars;
    }

    public void setLocalMaxCourseChars(int localMaxCourseChars) {
        this.localMaxCourseChars = localMaxCourseChars;
    }

    public Settings getSettings() {
        return settings;
    }

    public void setSettings(Settings settings) {
        this.settings = settings;
    }

    public OpenAi getOpenai() {
        return openai;
    }

    public void setOpenai(OpenAi openai) {
        this.openai = openai;
    }

    public Retry getRetry() {
        return retry;
    }

    public void setRetry(Retry retry) {
        this.retry = retry;
    }

    public Mock getMock() {
        return mock;
    }

    public void setMock(Mock mock) {
        this.mock = mock;
    }

    public Grpc getGrpc() {
        return grpc;
    }

    public void setGrpc(Grpc grpc) {
        this.grpc = grpc;
    }

    public Sse getSse() {
        return sse;
    }

    public void setSse(Sse sse) {
        this.sse = sse;
    }

    public static class OpenAi {

        private String apiKey = "";
        private String baseUrl = "http://ollama:11434/v1";
        private String model = "qwen2.5:3b-instruct";
        private double temperature = 0.4;
        private int maxTokens = 2400;
        private int timeoutSeconds = 90;

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public double getTemperature() {
            return temperature;
        }

        public void setTemperature(double temperature) {
            this.temperature = temperature;
        }

        public int getMaxTokens() {
            return maxTokens;
        }

        public void setMaxTokens(int maxTokens) {
            this.maxTokens = maxTokens;
        }

        public int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        public void setTimeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
        }
    }

    public static class Retry {

        private int maxAttempts = 3;
        private long initialDelayMs = 700;

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
        }

        public long getInitialDelayMs() {
            return initialDelayMs;
        }

        public void setInitialDelayMs(long initialDelayMs) {
            this.initialDelayMs = initialDelayMs;
        }
    }

    public static class Settings {

        private String secret = "";

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }
    }

    public static class Mock {

        private long streamDelayMs = 15;
        private String modelName = "revisia-mock-v1";

        public String getModelName() {
            return modelName;
        }

        public void setModelName(String modelName) {
            this.modelName = modelName;
        }

        public long getStreamDelayMs() {
            return streamDelayMs;
        }

        public void setStreamDelayMs(long streamDelayMs) {
            this.streamDelayMs = streamDelayMs;
        }
    }

    public static class Grpc {

        private boolean enabled = true;
        private int port = 9090;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }
    }

    public static class Sse {

        private long timeoutMs = 120000;
        private int executorThreads = 4;

        public long getTimeoutMs() {
            return timeoutMs;
        }

        public void setTimeoutMs(long timeoutMs) {
            this.timeoutMs = timeoutMs;
        }

        public int getExecutorThreads() {
            return executorThreads;
        }

        public void setExecutorThreads(int executorThreads) {
            this.executorThreads = executorThreads;
        }
    }
}
