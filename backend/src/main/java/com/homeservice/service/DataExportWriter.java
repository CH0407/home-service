package com.homeservice.service;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 轻量表格导出写入器：不引入第三方 Office 依赖，直接生成 Excel(.xlsx) 与 CSV。
 *
 * <ul>
 *     <li>CSV：UTF-8 BOM + 标准引号转义，Office / WPS 打开中文不乱码；</li>
 *     <li>XLSX：标准 OOXML 压缩包，使用 inlineStr 写入字符串，流式逐行输出；</li>
 *     <li>安全：过滤 XML 非法控制字符，CSV 文本字段防公式注入。</li>
 * </ul>
 */
public class DataExportWriter {

    private static final byte[] UTF8_BOM = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final int MAX_CELL_LENGTH = 32767;

    public void writeCsv(OutputStream out, List<ExportColumn> columns, RowProducer producer) throws IOException {
        out.write(UTF8_BOM);
        Writer writer = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
        writeCsvLine(writer, columns.stream().map(ExportColumn::label).toList());
        producer.produce(row -> {
            List<Object> values = columns.stream().map(col -> row.get(col.key())).toList();
            writeCsvLine(writer, values.stream().map(DataExportWriter::csvText).toList());
        });
        writer.flush();
    }

    public void writeXlsx(OutputStream out, String sheetName, List<ExportColumn> columns,
                          RowProducer producer) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8);
        putEntry(zip, "[Content_Types].xml", CONTENT_TYPES);
        putEntry(zip, "_rels/.rels", ROOT_RELS);
        putEntry(zip, "xl/workbook.xml", workbookXml(sheetName));
        putEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS);
        putEntry(zip, "xl/styles.xml", STYLES);

        zip.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
        Writer sheet = new BufferedWriter(new OutputStreamWriter(zip, StandardCharsets.UTF_8), 8192);
        sheet.write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sheet.write("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        sheet.write("<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" "
                + "activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>");
        writeCols(sheet, columns);
        sheet.write("<sheetData>");
        writeXlsxRow(sheet, 1, columns.stream().map(ExportColumn::label).toList(), columns, true);
        final int[] rowNumber = {1};
        producer.produce(row -> {
            rowNumber[0]++;
            List<Object> values = columns.stream().map(col -> row.get(col.key())).toList();
            writeXlsxRow(sheet, rowNumber[0], values, columns, false);
        });
        sheet.write("</sheetData></worksheet>");
        sheet.flush();
        zip.closeEntry();
        zip.finish();
        zip.flush();
    }

    private void writeCols(Writer sheet, List<ExportColumn> columns) throws IOException {
        sheet.write("<cols>");
        for (int i = 0; i < columns.size(); i++) {
            ExportColumn col = columns.get(i);
            double width = switch (col.type()) {
                case "datetime" -> 21;
                case "date" -> 13;
                case "money", "number" -> 14;
                case "boolean" -> 9;
                default -> Math.min(36, Math.max(12, col.label().length() * 2.2 + 4));
            };
            sheet.write("<col min=\"" + (i + 1) + "\" max=\"" + (i + 1) + "\" width=\"" + width
                    + "\" customWidth=\"1\"/>");
        }
        sheet.write("</cols>");
    }

    private void writeXlsxRow(Writer sheet, int rowNumber, List<?> values,
                              List<ExportColumn> columns, boolean header) throws IOException {
        sheet.write("<row r=\"" + rowNumber + "\">");
        for (int i = 0; i < values.size(); i++) {
            ExportColumn col = columns.get(i);
            String ref = columnName(i + 1) + rowNumber;
            Object value = values.get(i);
            if (!header && isNumeric(col.type()) && value instanceof Number number) {
                sheet.write("<c r=\"" + ref + "\"><v>" + numberText(number) + "</v></c>");
            } else {
                String text = cellText(value);
                sheet.write("<c r=\"" + ref + "\" t=\"inlineStr\"" + (header ? " s=\"1\"" : "") + "><is><t xml:space=\"preserve\">");
                sheet.write(escapeXml(text));
                sheet.write("</t></is></c>");
            }
        }
        sheet.write("</row>");
    }

    private static boolean isNumeric(String type) {
        return "money".equals(type) || "number".equals(type);
    }

    private String numberText(Number number) {
        if (number instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        if (number instanceof Double || number instanceof Float) {
            return BigDecimal.valueOf(number.doubleValue()).toPlainString();
        }
        return number.toString();
    }

    private void writeCsvLine(Writer writer, List<String> values) throws IOException {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                writer.write(',');
            }
            writer.write(csvEscape(values.get(i)));
        }
        writer.write("\r\n");
    }

    private static String csvText(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        String text = String.valueOf(value);
        // 文本字段防 CSV 公式注入；数字类型（Number）不处理
        if (value instanceof CharSequence && !text.isEmpty()) {
            char first = text.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                text = "'" + text;
            }
        }
        return text;
    }

    private static String csvEscape(String value) {
        if (value == null) {
            return "";
        }
        boolean needQuote = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        if (!needQuote) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private String cellText(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        if (text.length() > MAX_CELL_LENGTH) {
            text = text.substring(0, MAX_CELL_LENGTH);
        }
        return text;
    }

    private static String escapeXml(String text) {
        StringBuilder sb = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&apos;");
                default -> {
                    if (c == '\t' || c == '\n' || c == '\r' || c >= 0x20) {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    private static String columnName(int index) {
        StringBuilder sb = new StringBuilder();
        int n = index;
        while (n > 0) {
            int rem = (n - 1) % 26;
            sb.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return sb.toString();
    }

    private void putEntry(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private String workbookXml(String sheetName) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                + "<sheets><sheet name=\"" + escapeXml(safeSheetName(sheetName)) + "\" sheetId=\"1\" r:id=\"rId1\"/></sheets>"
                + "</workbook>";
    }

    private String safeSheetName(String name) {
        String text = name == null || name.isBlank() ? "导出数据" : name.trim();
        text = text.replaceAll("[\\\\/?*\\[\\]:]", "_");
        if (text.startsWith("'")) {
            text = text.substring(1);
        }
        if (text.endsWith("'")) {
            text = text.substring(0, text.length() - 1);
        }
        if (text.isBlank()) {
            text = "导出数据";
        }
        return text.length() > 31 ? text.substring(0, 31) : text;
    }

    private static final String CONTENT_TYPES = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
            + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
            + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
            + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
            + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
            + "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>"
            + "</Types>";

    private static final String ROOT_RELS = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
            + "</Relationships>";

    private static final String WORKBOOK_RELS = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
            + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
            + "</Relationships>";

    private static final String STYLES = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
            + "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
            + "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>"
            + "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill>"
            + "<fill><patternFill patternType=\"gray125\"/></fill></fills>"
            + "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>"
            + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
            + "<cellXfs count=\"2\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
            + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/></cellXfs>"
            + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
            + "</styleSheet>";

    public record ExportColumn(String key, String label, String type) {
    }

    @FunctionalInterface
    public interface RowConsumer {
        void accept(Map<String, Object> row) throws IOException;
    }

    @FunctionalInterface
    public interface RowProducer {
        void produce(RowConsumer consumer) throws IOException;
    }
}
