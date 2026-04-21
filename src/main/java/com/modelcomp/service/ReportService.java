package com.modelcomp.service;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.modelcomp.model.TestResult;

public class ReportService {

    public void generateReport(String outputPath, List<TestResult> allResults) throws IOException {
        new File(outputPath).getParentFile().mkdirs();
        ObjectMapper mapper = new ObjectMapper();

        // Compute per-model stats
        Map<String, List<TestResult>> byModel = new LinkedHashMap<>();
        for (TestResult r : allResults) {
            byModel.computeIfAbsent(r.getModel(), k -> new ArrayList<>()).add(r);
        }

        String winner = "";
        double bestScore = -1;
        Map<String, Double> avgScores = new LinkedHashMap<>();
        Map<String, Long> avgLatencies = new LinkedHashMap<>();

        for (Map.Entry<String, List<TestResult>> entry : byModel.entrySet()) {
            String model = entry.getKey();
            List<TestResult> results = entry.getValue();
            double avg = results.stream().mapToDouble(TestResult::getScore).average().orElse(0);
            long avgLat = (long) results.stream().mapToLong(TestResult::getLatencyMs)
                    .filter(l -> l >= 0).average().orElse(0);
            avgScores.put(model, avg);
            avgLatencies.put(model, avgLat);
            if (avg > bestScore) {
                bestScore = avg;
                winner = model;
            }
        }

        double overallAccuracy = allResults.stream()
                .mapToDouble(TestResult::getScore).average().orElse(0) * 100;

        long lowestLatency = avgLatencies.values().stream()
                .filter(l -> l > 0).mapToLong(Long::longValue).min().orElse(0);
        String fastestModel = avgLatencies.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .min(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse("N/A");

        int totalCases = (int) byModel.values().stream()
                .mapToLong(List::size).max().orElse(0);

        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        // Build scatter chart data
        List<Map<String, Object>> scatterList = new ArrayList<>();

        for (TestResult r : allResults) {
            if (r.getLatencyMs() >= 0) {
                Map<String, Object> point = new HashMap<>();
                point.put("x", r.getLatencyMs());
                point.put("y", r.getScore() * 100);
                point.put("label", r.getModel());
                scatterList.add(point);
            }
        }

        String scatterData = mapper.writeValueAsString(scatterList);


        // StringBuilder scatterData = new StringBuilder("[");
        // boolean first = true;
        // for (Map.Entry<String, Double> entry : avgScores.entrySet()) {
        //     if (!first) scatterData.append(",");
        //     first = false;
        //     double accuracy = entry.getValue() * 100;
        //     long latency = avgLatencies.getOrDefault(entry.getKey(), 0L);
        //     scatterData.append(String.format("{\"x\":%d,\"y\":%.1f,\"label\":\"%s\"}",
        //             latency, accuracy, escapeJs(entry.getKey())));
        // }
        // scatterData.append("]");

        // Build detail table rows
        StringBuilder tableRows = buildTableRows(allResults, byModel);

        // Build model legend rows for table header
        String modelColors = buildModelColors(byModel.keySet());

        String html = buildHtml(today, winner, String.format("%.1f%%", overallAccuracy),
                lowestLatency + "ms", fastestModel, totalCases,
                scatterData, tableRows.toString(), modelColors);

        try (FileWriter fw = new FileWriter(outputPath)) {
            fw.write(html);
        }
        System.out.println("Report generated: " + outputPath);
    }

    private StringBuilder buildTableRows(List<TestResult> allResults,
                                          Map<String, List<TestResult>> byModel) {
        StringBuilder sb = new StringBuilder();
        // Group by question preserving order
        List<String> questions = new ArrayList<>();
        Map<String, Map<String, TestResult>> byQuestion = new LinkedHashMap<>();
        for (TestResult r : allResults) {
            if (!byQuestion.containsKey(r.getQuestion())) {
                questions.add(r.getQuestion());
                byQuestion.put(r.getQuestion(), new LinkedHashMap<>());
            }
            byQuestion.get(r.getQuestion()).put(r.getModel(), r);
        }

        int caseNum = 1;
        for (String question : questions) {
            Map<String, TestResult> modelResults = byQuestion.get(question);
            String expectedAnswer = modelResults.values().iterator().next().getExpectedAnswer();

            // Test case header row
            sb.append(String.format("""
                    <tr class="question-row border-t-2 border-gray-100">
                        <td colspan="5" class="px-6 py-4 bg-blue-50/50">
                            <div class="flex items-start flex-col">
                                <div class="flex items-center space-x-2">
                                    <span class="bg-blue-600 text-white px-2 py-0.5 rounded text-[10px] font-black">TEST CASE #%03d</span>
                                    <span class="font-bold text-gray-900 text-base">"%s"</span>
                                </div>
                                <span class="text-xs text-gray-500 mt-1 italic">Target: %s</span>
                            </div>
                        </td>
                    </tr>
                    """, caseNum++, escapeHtml(question), escapeHtml(shorten(expectedAnswer, 100))));

            for (Map.Entry<String, TestResult> entry : modelResults.entrySet()) {
                TestResult r = entry.getValue();
                String scoreColor = r.getScore() >= 0.9 ? "text-green-600"
                        : r.getScore() >= 0.7 ? "text-yellow-600" : "text-red-600";
                String statusClass = "PASS".equals(r.getStatus()) ? "status-pass" : "status-fail";
                String latencyDisplay = r.getLatencyMs() < 0 ? "N/A" : r.getLatencyMs() + "ms";
                String cssTag = "model-tag tag-" + r.getModel().toLowerCase()
                        .replaceAll("[^a-z0-9]", "").substring(0, Math.min(6, r.getModel().length()));

                sb.append(String.format("""
                        <tr>
                            <td class="px-6 py-4 bg-white"><span class="%s">%s</span></td>
                            <td class="px-6 py-4 text-gray-600 bg-white">%s</td>
                            <td class="px-6 py-4 text-center font-bold %s bg-white border-l">%.2f</td>
                            <td class="px-6 py-4 text-center bg-white border-l">%s</td>
                            <td class="px-6 py-4 text-center bg-white border-l"><span class="px-2 py-1 rounded text-xs font-bold %s">%s</span></td>
                        </tr>
                        """, cssTag, escapeHtml(r.getModel()),
                        escapeHtml(shorten(r.getModelAnswer(), 200)),
                        scoreColor, r.getScore(), latencyDisplay, statusClass, r.getStatus()));
            }
        }
        return sb;
    }

    private String buildModelColors(Set<String> models) {
        // Simple color palette cycling
        String[] colors = {"#10a37f", "#d97757", "#1a73e8", "#7c3aed", "#dc2626", "#0891b2"};
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (String model : models) {
            sb.append(String.format("if(label.includes('%s')) return '%s'; ",
                    escapeJs(model.substring(0, Math.min(4, model.length()))),
                    colors[i % colors.length]));
            i++;
        }
        sb.append("return '#6b7280';");
        return sb.toString();
    }

    private String buildHtml(String date, String winner, String avgAccuracy,
                              String lowestLatency, String fastestModel, int totalCases,
                              String scatterData, String tableRows, String modelColors) {
        return """
                <!DOCTYPE html>
                <html lang="vi">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Báo Cáo Đánh Giá So Sánh Model</title>
                    <script src="https://cdn.tailwindcss.com"></script>
                    <script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.1"></script>
                    <style>
                        .card { background: white; border-radius: 0.75rem; border: 1px solid #e5e7eb; }
                        .winner-card { background: linear-gradient(135deg, #f0fdf4, #dcfce7); border: 1px solid #86efac; }
                        .chart-container { height: 400px; position: relative; }
                        .model-tag { padding: 2px 8px; border-radius: 4px; font-size: 0.75rem; font-weight: 600; }
                        .status-pass { background: #dcfce7; color: #15803d; }
                        .status-fail { background: #fee2e2; color: #dc2626; }
                    </style>
                </head>
                <body class="bg-gray-50 min-h-screen">
                <div class="max-w-7xl mx-auto px-4 py-8">
                    <!-- Header -->
                    <header class="mb-8 border-b pb-6 flex justify-between items-end">
                        <div>
                            <h1 class="text-3xl font-bold text-gray-900">Báo Cáo Đánh Giá So Sánh Model</h1>
                            <p class="text-gray-600 mt-2">Phân tích đối chiếu câu trả lời và hiệu suất giữa các mô hình AI trên cùng tập dữ liệu.</p>
                        </div>
                        <div class="text-right text-sm text-gray-500">
                            Cập nhật: """ + date + """
                        </div>
                    </header>

                    <!-- Metrics Summary Cards -->
                    <div class="grid grid-cols-1 md:grid-cols-4 gap-4 mb-8">
                        <div class="card p-5 winner-card">
                            <h3 class="text-xs font-bold text-green-700 uppercase tracking-wider flex items-center">
                                <span class="mr-2">🏆</span> Model Chiến Thắng
                            </h3>
                            <p class="text-3xl font-extrabold text-green-700 mt-1">""" + escapeHtml(winner) + """
                            </p>
                            <p class="text-xs text-green-600 mt-1 italic">Dựa trên điểm số Accuracy cao nhất</p>
                        </div>
                        <div class="card p-5 border-l-4 border-blue-500">
                            <h3 class="text-xs font-semibold text-gray-400 uppercase tracking-wider">Độ chính xác trung bình</h3>
                            <p class="text-2xl font-bold text-blue-600 mt-1">""" + avgAccuracy + """
                            </p>
                            <p class="text-xs text-gray-400 mt-1">Toàn bộ tập test</p>
                        </div>
                        <div class="card p-5 border-l-4 border-orange-500">
                            <h3 class="text-xs font-semibold text-gray-400 uppercase tracking-wider">Latency thấp nhất</h3>
                            <p class="text-2xl font-bold text-orange-500 mt-1">""" + lowestLatency + """
                            </p>
                            <p class="text-xs text-gray-400 mt-1">Ghi nhận bởi """ + escapeHtml(fastestModel) + """
                            </p>
                        </div>
                        <div class="card p-5 border-l-4 border-gray-500 text-gray-600">
                            <h3 class="text-xs font-semibold text-gray-400 uppercase tracking-wider">Số lượng Test Case</h3>
                            <p class="text-2xl font-bold text-gray-900 mt-1">""" + totalCases + """
                            </p>
                            <p class="text-xs text-gray-400 mt-1">Đã hoàn thành 100%</p>
                        </div>
                    </div>

                    <!-- Scatter Chart -->
                    <div class="grid grid-cols-1 gap-8 mb-12">
                        <div class="card p-6 shadow-md">
                            <div class="flex justify-between items-center mb-6">
                                <div>
                                    <h3 class="text-lg font-bold text-gray-800">Biểu đồ Tương Quan: Accuracy vs. Latency</h3>
                                    <p class="text-sm text-gray-500 mt-1">Model nằm ở góc trên cùng bên trái là mục tiêu tối ưu.</p>
                                </div>
                            </div>
                            <div class="chart-container">
                                <canvas id="scatterChart"></canvas>
                            </div>
                        </div>
                    </div>

                    <!-- Detailed Comparison Table -->
                    <div class="card overflow-hidden shadow-sm">
                        <div class="p-6 border-b border-gray-100 flex justify-between items-center bg-white">
                            <h3 class="text-lg font-bold text-gray-800">So Sánh Chi Tiết Giữa Các Model</h3>
                        </div>
                        <div class="overflow-x-auto">
                            <table class="w-full text-left border-collapse">
                                <thead>
                                    <tr class="bg-gray-800 text-white">
                                        <th class="px-6 py-4 text-xs font-bold uppercase w-32">Model</th>
                                        <th class="px-6 py-4 text-xs font-bold uppercase">Phản hồi của Model</th>
                                        <th class="px-6 py-4 text-xs font-bold uppercase text-center w-24 border-l border-gray-700">Score</th>
                                        <th class="px-6 py-4 text-xs font-bold uppercase text-center w-24 border-l border-gray-700">Time</th>
                                        <th class="px-6 py-4 text-xs font-bold uppercase text-center w-24 border-l border-gray-700">Status</th>
                                    </tr>
                                </thead>
                                <tbody class="divide-y divide-gray-200 text-sm">
                                """ + tableRows + """
                                </tbody>
                            </table>
                        </div>
                    </div>
                </div>

                <script>
                    document.addEventListener("DOMContentLoaded", function () {
                        const scatterPoints = %s;

                        const ctxScatter = document.getElementById('scatterChart').getContext('2d');

                        function getColor(label) {
                            if (!label) return '#6b7280';

                            // hash string → number
                            let hash = 0;
                            for (let i = 0; i < label.length; i++) {
                                hash = label.charCodeAt(i) + ((hash << 5) - hash);
                            }

                            // convert to color
                            const r = (hash >> 0) & 255;
                            const g = (hash >> 8) & 255;
                            const b = (hash >> 16) & 255;

                            return `rgb(${Math.abs(r)}, ${Math.abs(g)}, ${Math.abs(b)})`;
                        }

                        console.log("scatterPoints:", scatterPoints);

                        if (!Array.isArray(scatterPoints)) {
                            console.error("scatterPoints is not array");
                        }

                        const grouped = {};

                        scatterPoints.forEach(p => {
                            const key = p.label || "Unknown";
                            if (!grouped[key]) {
                                grouped[key] = [];
                            }
                            grouped[key].push({ x: p.x, y: p.y });
                        });

                        const datasets = Object.keys(grouped).map(label => ({
                            label: label,
                            data: grouped[label],
                            backgroundColor: getColor(label),
                            pointRadius: 14,
                            pointHoverRadius: 18,
                            borderWidth: 3,
                            borderColor: '#ffffff'
                        }));
                        new Chart(ctxScatter, {
                            type: 'scatter',
                            data: {
                                datasets: datasets
                            },
                            options: {
                                plugins: {
                                    legend: {
                                        display: true
                                    }
                                }
                            }
                        });
                    });
                    </script>
                </body>
                </html>
                """.formatted(scatterData, modelColors);
    }

    private static String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String escapeJs(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\").replace("'", "\\'").replace("\"", "\\\"");
    }

    private static String shorten(String text, int max) {
        if (text == null) return "";
        return text.length() > max ? text.substring(0, max) + "..." : text;
    }
}
