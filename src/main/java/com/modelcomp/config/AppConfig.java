package com.modelcomp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelcomp.model.ModelConfig;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

public class AppConfig {
    private List<ModelConfig> models;
    private ModelConfig evaluator;

    public static AppConfig load(String configPath) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        Map<?, ?> raw = mapper.readValue(new File(configPath), Map.class);

        AppConfig config = new AppConfig();
        config.models = mapper.convertValue(raw.get("models"),
                mapper.getTypeFactory().constructCollectionType(List.class, ModelConfig.class));
        config.evaluator = mapper.convertValue(raw.get("evaluator"), ModelConfig.class);
        return config;
    }

    public List<ModelConfig> getModels() { return models; }
    public ModelConfig getEvaluator() { return evaluator; }
}
