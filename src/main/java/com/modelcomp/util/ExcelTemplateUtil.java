package com.modelcomp.util;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;

/**
 * Utility for filling Excel (.xlsx) templates with dynamic data.
 *
 * <p>Template variables use the {@code $variableName} syntax.
 * Variables that occupy an entire cell are treated as table column placeholders
 * and are expanded row-by-row from {@code dataList}.
 * Variables embedded in longer strings (e.g. "Report date: $today") are treated
 * as scalar substitutions and resolved from {@code globalVars} or built-in defaults.
 *
 * <p>Built-in global variable: {@code $today} — current date formatted {@code dd/MM/yyyy}.
 *
 * <p>Usage:
 * <pre>
 *   List&lt;Map&lt;String,Object&gt;&gt; rows = ...;  // keys: symbol, txdate, execType, ...
 *   byte[] result = ExcelTemplateUtil.fillTemplate(base64Template, rows);
 * </pre>
 */
public class ExcelTemplateUtil {

    // Matches a cell whose entire string value is exactly "$varName"
    private static final Pattern FULL_VAR = Pattern.compile("^\\$([a-zA-Z_][a-zA-Z0-9_]*)$");
    // Matches any "$varName" occurrence within a string
    private static final Pattern ANY_VAR  = Pattern.compile("\\$([a-zA-Z_][a-zA-Z0-9_]*)");

    /**
     * Fill template using only the built-in global variable {@code $today}.
     *
     * @param templateBase64 Base64-encoded .xlsx template
     * @param dataList       Rows of data; each map's keys match template {@code $variable} names
     * @return Filled .xlsx bytes
     */
    public static byte[] fillTemplate(String templateBase64,
                                      List<Map<String, Object>> dataList) throws IOException {
        Map<String, Object> globalVars = new HashMap<>();
        globalVars.put("today", LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        return fillTemplate(templateBase64, dataList, globalVars);
    }

    /**
     * Fill template with explicit global (scalar) variables in addition to table data rows.
     *
     * @param templateBase64 Base64-encoded .xlsx template
     * @param dataList       Rows of data; each map's keys match template {@code $variable} names
     * @param globalVars     Scalar variables for substitution in non-table cells
     *                       (automatically includes {@code $today} unless overridden)
     * @return Filled .xlsx bytes
     */
    public static byte[] fillTemplate(String templateBase64,
                                      List<Map<String, Object>> dataList,
                                      Map<String, Object> globalVars) throws IOException {
        byte[] templateBytes = Base64.getDecoder().decode(templateBase64);

        // Merge built-in defaults (caller-supplied values take precedence)
        Map<String, Object> effectiveGlobals = new HashMap<>();
        effectiveGlobals.put("today", LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        if (globalVars != null) effectiveGlobals.putAll(globalVars);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(templateBytes))) {
            Sheet sheet = wb.getSheetAt(0);

            // Find template rows bottom-up to avoid row-shift conflicts
            List<Integer> templateRowNums = findTemplateRows(sheet);
            templateRowNums.sort(Collections.reverseOrder());
            for (int rowNum : templateRowNums) {
                expandTemplateRow(sheet, rowNum, dataList);
            }

            // Substitute any remaining $variable patterns (scalar / global vars)
            substituteGlobalVars(sheet, effectiveGlobals);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            wb.write(baos);
            return baos.toByteArray();
        }
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /**
     * Returns 0-based row indices of rows that contain at least one cell whose
     * entire string value is exactly a {@code $variableName} placeholder.
     */
    private static List<Integer> findTemplateRows(Sheet sheet) {
        List<Integer> result = new ArrayList<>();
        for (Row row : sheet) {
            if (row == null) continue;
            for (Cell cell : row) {
                if (cell.getCellType() == CellType.STRING
                        && FULL_VAR.matcher(cell.getStringCellValue()).matches()) {
                    result.add(row.getRowNum());
                    break;
                }
            }
        }
        return result;
    }

    /**
     * Expands the template row at {@code templateRowNum} into one row per data record.
     * Shifts subsequent rows down as needed to make room.
     */
    private static void expandTemplateRow(Sheet sheet, int templateRowNum,
                                          List<Map<String, Object>> dataList) {
        Row templateRow = sheet.getRow(templateRowNum);
        if (templateRow == null || dataList.isEmpty()) return;

        // Build column → variable name mapping from template row
        Map<Integer, String> colToVar = new LinkedHashMap<>();
        for (Cell cell : templateRow) {
            if (cell.getCellType() == CellType.STRING) {
                Matcher m = FULL_VAR.matcher(cell.getStringCellValue());
                if (m.matches()) {
                    colToVar.put(cell.getColumnIndex(), m.group(1));
                }
            }
        }

        int insertCount = dataList.size() - 1;
        if (insertCount > 0) {
            int lastRow = sheet.getLastRowNum();
            if (templateRowNum + 1 <= lastRow) {
                sheet.shiftRows(templateRowNum + 1, lastRow, insertCount);
            }
        }

        // Fill the original template row with the first record
        fillRowData(templateRow, colToVar, dataList.get(0));

        // Create and fill rows for subsequent records
        for (int i = 1; i < dataList.size(); i++) {
            Row newRow = sheet.createRow(templateRowNum + i);
            copyRow(templateRow, newRow);
            fillRowData(newRow, colToVar, dataList.get(i));
        }
    }

    /** Writes data record values into the cells mapped by {@code colToVar}. */
    private static void fillRowData(Row row, Map<Integer, String> colToVar,
                                    Map<String, Object> data) {
        for (Map.Entry<Integer, String> entry : colToVar.entrySet()) {
            int col = entry.getKey();
            String varName = entry.getValue();
            Object value = data.getOrDefault(varName, "");
            Cell cell = row.getCell(col);
            if (cell == null) cell = row.createCell(col);
            setCellValue(cell, value);
        }
    }

    /** Sets a cell value, choosing numeric vs. string type based on the Java type. */
    private static void setCellValue(Cell cell, Object value) {
        if (value instanceof Number) {
            cell.setCellValue(((Number) value).doubleValue());
        } else if (value instanceof Boolean) {
            cell.setCellValue((Boolean) value);
        } else {
            cell.setCellValue(value != null ? value.toString() : "");
        }
    }

    /**
     * Replaces every {@code $varName} occurrence found inside string cells
     * using values from {@code vars}. Leaves the placeholder unchanged if
     * the variable is not found in the map.
     */
    private static void substituteGlobalVars(Sheet sheet, Map<String, Object> vars) {
        for (Row row : sheet) {
            if (row == null) continue;
            for (Cell cell : row) {
                if (cell.getCellType() == CellType.STRING) {
                    String val = cell.getStringCellValue();
                    Matcher m = ANY_VAR.matcher(val);
                    if (!m.find()) continue;
                    m.reset();
                    StringBuffer sb = new StringBuffer();
                    while (m.find()) {
                        String varName = m.group(1);
                        Object replacement = vars.get(varName);
                        m.appendReplacement(sb, replacement != null
                                ? Matcher.quoteReplacement(replacement.toString())
                                : Matcher.quoteReplacement(m.group(0)));
                    }
                    m.appendTail(sb);
                    cell.setCellValue(sb.toString());
                }
            }
        }
    }

    /** Copies height, cell types, values, and styles from {@code src} to {@code dest}. */
    private static void copyRow(Row src, Row dest) {
        dest.setHeight(src.getHeight());
        for (Cell srcCell : src) {
            Cell destCell = dest.createCell(srcCell.getColumnIndex());
            destCell.setCellStyle(srcCell.getCellStyle());
            switch (srcCell.getCellType()) {
                case STRING:  destCell.setCellValue(srcCell.getStringCellValue());  break;
                case NUMERIC: destCell.setCellValue(srcCell.getNumericCellValue()); break;
                case BOOLEAN: destCell.setCellValue(srcCell.getBooleanCellValue()); break;
                case FORMULA: destCell.setCellFormula(srcCell.getCellFormula());    break;
                default: break;
            }
        }
    }
}
