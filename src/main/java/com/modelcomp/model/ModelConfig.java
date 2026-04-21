package com.modelcomp.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public class ModelConfig {
    private String name;

    @JsonProperty("api_url")
    private String apiUrl;

    @JsonProperty("api_key")
    private String apiKey;

    @JsonProperty("model_id")
    private String modelId;

    private String provider; // "anthropic" or null/omit for OpenAI-compatible

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getApiUrl() { return apiUrl; }
    public void setApiUrl(String apiUrl) { this.apiUrl = apiUrl; }

    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }

    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public boolean isAnthropic() {
        return "anthropic".equalsIgnoreCase(provider);
    }

    public boolean isGemini() {
        return "gemini".equalsIgnoreCase(provider);
    }
}
