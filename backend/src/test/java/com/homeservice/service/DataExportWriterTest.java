package com.homeservice.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 导出写入器单元测试：10 万条边界、CSV 防注入、XML 转义与中文编码。 */
class DataExportWriterTest {

    private final DataExportWriter writer = new DataExportWriter();
    private final List<DataExportWriter.ExportColumn> columns = List.of(
            new DataExportWriter.ExportColumn("id", "编号", "number"),
            new DataExportWriter.ExportColumn("name", "名称", "text"));

    @Test
    @DisplayName("边界数据量：10 万条 CSV 正常流式输出")
    void writeCsvWithHundredThousandRows() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writer.writeCsv(out, columns, producer(100_000, "用户"));
        byte[] bytes = out.toByteArray();
        assertEquals((byte) 0xEF, bytes[0]);
        String content = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(content.startsWith("\uFEFF编号,名称\r\n"));
        String[] lines = content.split("\r\n");
        assertEquals(100_001, lines.length);
        assertEquals("100000,用户100000", lines[100_000]);
    }

    @Test
    @DisplayName("边界数据量：10 万条 XLSX 正常流式输出")
    void writeXlsxWithHundredThousandRows() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writer.writeXlsx(out, "测试数据", columns, producer(100_000, "用户"));
        byte[] bytes = out.toByteArray();
        assertEquals('P', bytes[0]);
        assertEquals('K', bytes[1]);

        String sheet = readEntry(bytes, "xl/worksheets/sheet1.xml");
        assertTrue(sheet.contains("<row r=\"1\">"));
        assertTrue(sheet.contains("<row r=\"100001\">"));
        assertTrue(sheet.contains("用户100000"));
        assertTrue(sheet.contains("<v>100000</v>"));
    }

    @Test
    @DisplayName("安全与兼容：CSV 公式注入防护、XLSX XML 转义")
    void escapeDangerousCsvAndXmlContent() throws Exception {
        Map<String, Object> csvRow = new HashMap<>();
        csvRow.put("id", 1);
        csvRow.put("name", "=cmd|' /C calc'!A0");
        ByteArrayOutputStream csv = new ByteArrayOutputStream();
        writer.writeCsv(csv, columns, consumer -> consumer.accept(csvRow));
        String csvText = csv.toString(StandardCharsets.UTF_8);
        assertTrue(csvText.contains("1,'=cmd|' /C calc'!A0\r\n"));

        Map<String, Object> xmlRow = new HashMap<>();
        xmlRow.put("id", 2);
        xmlRow.put("name", "<tag>&\"'");
        ByteArrayOutputStream xlsx = new ByteArrayOutputStream();
        writer.writeXlsx(xlsx, "测试/数据", columns, consumer -> consumer.accept(xmlRow));
        String sheet = readEntry(xlsx.toByteArray(), "xl/worksheets/sheet1.xml");
        assertTrue(sheet.contains("&lt;tag&gt;&amp;&quot;&apos;"));
        String workbook = readEntry(xlsx.toByteArray(), "xl/workbook.xml");
        assertTrue(workbook.contains("测试_数据"));
    }

    private DataExportWriter.RowProducer producer(int max, String prefix) {
        return consumer -> {
            for (int i = 1; i <= max; i++) {
                Map<String, Object> row = new HashMap<>();
                row.put("id", i);
                row.put("name", prefix + i);
                consumer.accept(row);
            }
        };
    }

    private String readEntry(byte[] zipBytes, String name) throws Exception {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(zipBytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().equals(name)) {
                    return new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        return "";
    }
}
