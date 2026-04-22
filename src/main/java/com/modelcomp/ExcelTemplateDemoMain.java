package com.modelcomp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.modelcomp.util.ExcelTemplateUtil;

/**
 * Demo runner for ExcelTemplateUtil.
 *
 * Usage: java -cp ... com.modelcomp.ExcelTemplateDemoMain [template.xlsx] [output.xlsx]
 *
 * If no arguments are provided, uses default paths:
 *   template: src/test/resources/template.xlsx
 *   output:   output/filled_result.xlsx
 */
public class ExcelTemplateDemoMain {

    public static void main(String[] args) throws Exception {
        String templatePath = args.length > 0 ? args[0] : "src/test/resources/template.xlsx";
        String outputPath   = args.length > 1 ? args[1] : "output/filled_result.xlsx";

        System.out.println("=== Excel Template Fill Demo ===");
        System.out.println("Template : " + templatePath);
        System.out.println("Output   : " + outputPath);

        // 1. Read template and encode to base64
        Path tplFile = Paths.get(templatePath);
        if (!Files.exists(tplFile)) {
            System.err.println("Template file not found: " + templatePath);
            System.err.println("Place your .xlsx template at that path and re-run.");
            System.exit(1);
        }
        byte[] templateBytes = Files.readAllBytes(tplFile);
        String templateBase64 = Base64.getEncoder().encodeToString(templateBytes);
        System.out.println("Template loaded (" + templateBytes.length + " bytes)");

        // 2. Build sample transaction rows matching template $variable names
        List<Map<String, Object>> rows = buildSampleRows();
        System.out.println("Sample rows     : " + rows.size());

        // 3. Build scalar (global) variables for cells outside the table
        Map<String, Object> globalVars = buildGlobalVars(rows);

        // 4. Fill the template
        System.out.println("Filling template...");
        byte[] result = ExcelTemplateUtil.fillTemplate(templateBase64, rows, globalVars);

        // 5. Save output
        Path out = Paths.get(outputPath);
        Files.createDirectories(out.getParent());
        Files.write(out, result);
        System.out.println("Done! Output saved to: " + out.toAbsolutePath());
    }

    // -------------------------------------------------------------------------
    // Sample data
    // -------------------------------------------------------------------------

    /** Returns sample stock transaction rows that match the template $variables. */
    private static List<Map<String, Object>> buildSampleRows() {
        List<Map<String, Object>> rows = new ArrayList<>();

        // Each map key = variable name used in the template (e.g. $symbol → "symbol")
        rows.add(row("VCB",  "01/11/2025", "NB", 1000, 89500.0,  89500000.0,  447500.0, 89947500.0));
        rows.add(row("VCB",  "05/11/2025", "NS", 500,  91000.0,  45500000.0,  227500.0, 45272500.0));
        rows.add(row("HPG",  "10/11/2025", "NB", 2000, 24300.0,  48600000.0,  243000.0, 48843000.0));
        rows.add(row("HPG",  "15/11/2025", "NS", 2000, 25100.0,  50200000.0,  251000.0, 49949000.0));
        rows.add(row("FPT",  "20/11/2025", "NB", 300,  135000.0, 40500000.0,  202500.0, 40702500.0));
        rows.add(row("FPT",  "25/11/2025", "NS", 300,  140000.0, 42000000.0,  210000.0, 41790000.0));
        rows.add(row("MBB",  "01/12/2025", "NB", 3000, 22000.0,  66000000.0,  330000.0, 66330000.0));
        rows.add(row("MBB",  "10/12/2025", "NS", 3000, 23500.0,  70500000.0,  352500.0, 70147500.0));
        rows.add(row("TCB",  "15/12/2025", "NB", 1500, 31000.0,  46500000.0,  232500.0, 46732500.0));
        rows.add(row("TCB",  "22/04/2026", "NS", 1500, 33000.0,  49500000.0,  247500.0, 49252500.0));

        return rows;
    }

    private static Map<String, Object> row(String symbol, String txdate, String execType,
                                            int volume, double price, double value,
                                            double fee, double netValue) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("symbol",   symbol);
        m.put("txdate",   txdate);
        m.put("execType", execType);
        m.put("orderQtty",   volume);
        m.put("quotePrice",    price);
        m.put("value",    value);
        m.put("fee",      fee);
        m.put("netValue", netValue);
        return m;
    }

    /**
     * Builds global (scalar) vars: account info, date range, and summary totals
     * computed from the rows.
     */
    private static Map<String, Object> buildGlobalVars(List<Map<String, Object>> rows) {
        double totalValue  = rows.stream().mapToDouble(r -> (double) r.get("value")).sum();
        double totalFee    = rows.stream().mapToDouble(r -> (double) r.get("fee")).sum();
        double totalNet    = rows.stream().mapToDouble(r -> (double) r.get("netValue")).sum();

        Map<String, Object> g = new LinkedHashMap<>();
        g.put("custodyId",  "105C149949");
        g.put("accountId",  "0001099994");
        g.put("fromDate",   "01/11/2025");
        g.put("toDate",     "22/04/2026");
        g.put("totalValue", String.format("%.0f", totalValue));
        g.put("totalFee",   String.format("%.0f", totalFee));
        g.put("totalNet",   String.format("%.0f", totalNet));
        // $today is added automatically by ExcelTemplateUtil
        return g;
    }
}
