package com.modelcomp.model;

public class TestResult {
    private String model;
    private String id;
    private String group;
    private String question;
    private String expectedAnswer;
    private String criteria;
    private String modelAnswer;
    private long latencyMs;
    private double score;
    private String status; // PASS or FAIL

    public TestResult(String model, TestCase testCase, String modelAnswer, long latencyMs) {
        this.model = model;
        this.id = testCase.getId();
        this.group = testCase.getGroup();
        this.question = testCase.getQuestion();
        this.expectedAnswer = testCase.getExpectedAnswer();
        this.criteria = testCase.getCriteria();
        this.modelAnswer = modelAnswer;
        this.latencyMs = latencyMs;
        this.score = 0.0;
        this.status = "PENDING";
    }

    public String getModel() { return model; }
    public String getId() { return id; }
    public String getGroup() { return group; }
    public String getQuestion() { return question; }
    public String getExpectedAnswer() { return expectedAnswer; }
    public String getCriteria() { return criteria; }
    public String getModelAnswer() { return modelAnswer; }
    public long getLatencyMs() { return latencyMs; }
    public double getScore() { return score; }
    public String getStatus() { return status; }

    public void setScore(double score) {
        this.score = score;
        this.status = score >= 0.7 ? "PASS" : "FAIL";
    }
}
