package com.modelcomp.model;

public class TestCase {
    private String id;
    private String group;
    private String question;
    private String expectedAnswer;
    private String criteria; // Tiêu chí chấm

    public TestCase(String id, String group, String question, String expectedAnswer, String criteria) {
        this.id = id;
        this.group = group;
        this.question = question;
        this.expectedAnswer = expectedAnswer;
        this.criteria = criteria;
    }

    public String getId() { return id; }
    public String getGroup() { return group; }
    public String getQuestion() { return question; }
    public String getExpectedAnswer() { return expectedAnswer; }
    public String getCriteria() { return criteria; }
}
