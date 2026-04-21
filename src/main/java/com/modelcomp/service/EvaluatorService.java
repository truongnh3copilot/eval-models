package com.modelcomp.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelcomp.model.ModelConfig;
import com.modelcomp.model.TestResult;
import com.modelcomp.util.HttpUtil;

import java.util.*;

public class EvaluatorService {
    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * Batch-evaluate all results for a model in a single API call to save tokens.
     * Includes scoring criteria (Tiêu chí chấm) in the prompt for accurate evaluation.
     */
    public void evaluate(ModelConfig evaluator, List<TestResult> results) throws Exception {
        System.out.println("  Evaluating " + results.size() + " results with " + evaluator.getName() + "...");

        List<Map<String, String>> testCases = new ArrayList<>();
        for (int i = 0; i < results.size(); i++) {
            TestResult r = results.get(i);
            Map<String, String> tc = new LinkedHashMap<>();
            tc.put("index", String.valueOf(i));
            tc.put("question", r.getQuestion());
            tc.put("expected", r.getExpectedAnswer());
            tc.put("criteria", r.getCriteria());
            tc.put("model_answer", r.getModelAnswer());
            testCases.add(tc);
        }

        String prompt = "You are an accuracy evaluator. For each test case, score the model answer " +
                "vs expected answer from 0.0 to 1.0. Use the provided scoring criteria (criteria field) " +
                "as the primary guide for evaluation. Consider semantic accuracy, not just word matching.\n" +
                "Return ONLY a JSON array with no extra text: [{\"index\": 0, \"score\": 0.95, \"pass\": true}, ...]\n\n" +
                "Test cases:\n" + mapper.writeValueAsString(testCases);

        String content = evaluator.isGemini()
                ? callGemini(evaluator, prompt)
                : evaluator.isAnthropic()
                    ? callAnthropic(evaluator, prompt)
                    : callOpenAI(evaluator, prompt);

        // Strip markdown code blocks if present
        content = content.replaceAll("```json\\s*", "").replaceAll("```\\s*", "").trim();

        JsonNode scores = mapper.readTree(content);
        for (JsonNode scoreNode : scores) {
            int index = scoreNode.path("index").asInt();
            double score = scoreNode.path("score").asDouble();
            if (index >= 0 && index < results.size()) {
                results.get(index).setScore(score);
            }
        }
    }

    private String callOpenAI(ModelConfig evaluator, String prompt) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", evaluator.getModelId());
        body.put("messages", List.of(Map.of("role", "user", "content", prompt)));

        Map<String, String> headers = Map.of("Authorization", "Bearer " + evaluator.getApiKey());
        String response = HttpUtil.post(evaluator.getApiUrl(), mapper.writeValueAsString(body), headers);

        JsonNode root = mapper.readTree(response);
        return root.path("choices").get(0).path("message").path("content").asText();
    }

    private String callAnthropic(ModelConfig evaluator, String prompt) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", evaluator.getModelId());
        body.put("max_tokens", 2048);
        body.put("messages", List.of(Map.of("role", "user", "content", prompt)));

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-api-key", evaluator.getApiKey());
        headers.put("anthropic-version", "2023-06-01");

        String response = HttpUtil.post(evaluator.getApiUrl(), mapper.writeValueAsString(body), headers);

        JsonNode root = mapper.readTree(response);
        return root.path("content").get(0).path("text").asText();
    }

    // Gemini: POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={api_key}
    private String callGemini(ModelConfig evaluator, String prompt) throws Exception {
        String url = evaluator.getApiUrl() + "?key=" + evaluator.getApiKey();

        Map<String, Object> part = Map.of("text", prompt);
        Map<String, Object> content = Map.of("role", "user", "parts", List.of(part));
        Map<String, Object> body = Map.of("contents", List.of(content));

        String response = HttpUtil.post(url, mapper.writeValueAsString(body), Map.of());

        JsonNode root = mapper.readTree(response);
        return root.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText();
    }
}
