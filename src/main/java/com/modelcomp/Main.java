package com.modelcomp;

import java.util.ArrayList;
import java.util.List;

import com.modelcomp.config.AppConfig;
import com.modelcomp.model.ModelConfig;
import com.modelcomp.model.TestCase;
import com.modelcomp.model.TestResult;
import com.modelcomp.service.CsvService;
import com.modelcomp.service.EvaluatorService;
import com.modelcomp.service.ModelCallerService;
import com.modelcomp.service.ReportService;

public class Main {
    private static final String CONFIG_PATH = "config.json";
    private static final String QUESTIONS_PATH = "questions.csv";
    private static final String OUTPUT_CSV = "output/results.csv";
    private static final String OUTPUT_HTML = "output/report.html";

    

    public static void main(String[] args) throws Exception {
        System.out.println("=== AI Model Comparator ===");

        // 1. Load configuration
        System.out.println("\n[1/5] Loading config from: " + CONFIG_PATH);
        AppConfig config = AppConfig.load(CONFIG_PATH);
        System.out.println("  Models: " + config.getModels().size());
        System.out.println("  Evaluator: " + config.getEvaluator().getName());

        // 2. Read questions
        System.out.println("\n[2/5] Reading questions from: " + QUESTIONS_PATH);
        CsvService csvService = new CsvService();
        List<TestCase> testCases = csvService.readQuestions(QUESTIONS_PATH);
        System.out.println("  Questions loaded: " + testCases.size());

        // 3. Call each model
        System.out.println("\n[3/5] Calling models...");
        ModelCallerService callerService = new ModelCallerService();
        List<TestResult> allResults = new ArrayList<>();

        for (ModelConfig model : config.getModels()) {
            List<TestResult> modelResults = callerService.callModel(model, testCases);
            allResults.addAll(modelResults);

            // 4. Evaluate this model's results in batch
            System.out.println("\n[4/5] Evaluating model: " + model.getName());
            EvaluatorService evaluatorService = new EvaluatorService();
            try {
                evaluatorService.evaluate(config.getEvaluator(), modelResults);
            } catch (Exception e) {
                System.err.println("  Evaluation failed for " + model.getName() + ": " + e.getMessage());
            }
        }

        // 5. Write CSV results
        System.out.println("\n[5/5] Writing output...");
        csvService.writeResults(OUTPUT_CSV, allResults);
        System.out.println("  Results CSV: " + OUTPUT_CSV);

        // Generate HTML report
        ReportService reportService = new ReportService();
        reportService.generateReport(OUTPUT_HTML, allResults);
        System.out.println("  Report HTML: " + OUTPUT_HTML);

        // Print summary
        System.out.println("\n=== Summary ===");
        long totalPass = allResults.stream().filter(r -> "PASS".equals(r.getStatus())).count();
        System.out.printf("Total results: %d | PASS: %d | FAIL: %d%n",
                allResults.size(), totalPass, allResults.size() - totalPass);
        double overallAccuracy = allResults.stream()
                .mapToDouble(TestResult::getScore).average().orElse(0) * 100;
        System.out.printf("Overall accuracy: %.1f%%%n", overallAccuracy);
        System.out.println("Done!");
    }
}
