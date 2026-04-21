package com.modelcomp.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelcomp.model.ModelConfig;
import com.modelcomp.model.TestCase;
import com.modelcomp.model.TestResult;
import com.modelcomp.util.HttpUtil;

public class ModelCallerService {
    private final ObjectMapper mapper = new ObjectMapper();

    public List<TestResult> callModel(ModelConfig model, List<TestCase> testCases) {
        List<TestResult> results = new ArrayList<>();
        System.out.println("  Testing model: " + model.getName());

        for (int i = 0; i < testCases.size(); i++) {
            TestCase tc = testCases.get(i);
            System.out.printf("    [%d/%d] %s...%n", i + 1, testCases.size(),
                    tc.getQuestion().substring(0, Math.min(50, tc.getQuestion().length())));
            try {
                long start = System.currentTimeMillis();
                String answer;
                if (model.isAnthropic()) {
                    answer = callAnthropic(model, tc.getQuestion());
                } else if (model.isGemini()) {
                    answer = callGemini(model, tc.getQuestion());
                } else {
                    answer = callOpenAI(model, tc.getQuestion());
                }
                long latency = System.currentTimeMillis() - start;
                results.add(new TestResult(model.getName(), tc, answer, latency));
            } catch (Exception e) {
                System.err.println("    ERROR: " + e.getMessage());
                results.add(new TestResult(model.getName(), tc, "ERROR: " + e.getMessage(), -1));
            }
        }
        return results;
    }

    private String callOpenAI(ModelConfig model, String question) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model.getModelId());
        body.put("input", List.of(Map.of("role", "user", "content", question)));

        Map<String, String> headers = Map.of(
            "Authorization", "Bearer " + model.getApiKey()
        );

        String response = HttpUtil.post(model.getApiUrl(), mapper.writeValueAsString(body), headers);

        JsonNode root = mapper.readTree(response);

        for (JsonNode item : root.path("output")) {
            if ("message".equals(item.path("type").asText())) {
                for (JsonNode content : item.path("content")) {
                    if ("output_text".equals(content.path("type").asText())) {
                        return content.path("text").asText();
                    }
                }
            }
        }

        return "";
    }

    private String callAnthropic(ModelConfig model, String question) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model.getModelId());
        body.put("max_tokens", 1024);
        body.put("messages", List.of(Map.of("role", "user", "content", question)));

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-api-key", model.getApiKey());
        headers.put("anthropic-version", "2023-06-01");

        String response = HttpUtil.post(model.getApiUrl(), mapper.writeValueAsString(body), headers);

        JsonNode root = mapper.readTree(response);
        return root.path("content").get(0).path("text").asText();
    }

    // Gemini: POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={api_key}
    private String callGemini(ModelConfig model, String question) throws Exception {
        String url = model.getApiUrl() + "?key=" + model.getApiKey();

        Map<String, Object> part = Map.of("text", question);
        Map<String, Object> content = Map.of("role", "user", "parts", List.of(part));
        Map<String, Object> body = Map.of("contents", List.of(content));

        String response = HttpUtil.post(url, mapper.writeValueAsString(body), Map.of());

        JsonNode root = mapper.readTree(response);
        return root.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText();
    }
}
