package com.modelcomp.service;

import com.modelcomp.model.TestCase;
import com.modelcomp.model.TestResult;
import com.opencsv.CSVReader;
import com.opencsv.CSVWriter;
import com.opencsv.exceptions.CsvException;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

public class CsvService {

    // New CSV format: ID,Nhóm,Câu hỏi,Câu trả lời mẫu,Tiêu chí chấm
    public List<TestCase> readQuestions(String csvPath) throws IOException, CsvException {
        List<TestCase> cases = new ArrayList<>();
        try (CSVReader reader = new CSVReader(new FileReader(csvPath))) {
            List<String[]> rows = reader.readAll();
            // Skip header row
            for (int i = 1; i < rows.size(); i++) {
                String[] row = rows.get(i);
                if (row.length >= 5 && !row[0].isBlank()) {
                    cases.add(new TestCase(
                            row[0].trim(),  // ID
                            row[1].trim(),  // Nhóm
                            row[2].trim(),  // Câu hỏi
                            row[3].trim(),  // Câu trả lời mẫu
                            row[4].trim()   // Tiêu chí chấm
                    ));
                }
            }
        }
        return cases;
    }

    public void writeResults(String outputPath, List<TestResult> results) throws IOException {
        new File(outputPath).getParentFile().mkdirs();
        try (CSVWriter writer = new CSVWriter(new FileWriter(outputPath))) {
            writer.writeNext(new String[]{"id", "group", "model", "question", "expected_answer",
                    "criteria", "model_answer", "latency_ms", "score", "status"});
            for (TestResult r : results) {
                writer.writeNext(new String[]{
                        r.getId(),
                        r.getGroup(),
                        r.getModel(),
                        r.getQuestion(),
                        r.getExpectedAnswer(),
                        r.getCriteria(),
                        r.getModelAnswer(),
                        String.valueOf(r.getLatencyMs()),
                        String.format("%.2f", r.getScore()),
                        r.getStatus()
                });
            }
        }
    }
}
