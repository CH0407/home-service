package com.homeservice;

import com.homeservice.entity.AuditLog;
import com.homeservice.repository.AuditLogRepository;
import com.homeservice.support.PermissionMockDataInitializer;
import com.homeservice.support.PermissionMockDataInitializer.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理端数据查看与导出接口集成测试。
 *
 * <p>覆盖角色权限、筛选排序分页、CSV/Excel 导出、文件命名、导出审计与边界校验。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminDataCenterApiTest {

    private static final String AUTH = "Authorization";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PermissionMockDataInitializer mockDataInitializer;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    // ------------------------------------------------------------------
    // 1. 角色权限控制
    // ------------------------------------------------------------------

    @Test
    @DisplayName("权限：普通用户与服务人员访问数据模块均返回 403")
    void ordinaryUsersCannotAccessDataModule() throws Exception {
        for (String token : List.of(data.tokenA(), data.tokenStaff())) {
            mockMvc.perform(get("/api/v1/admin/data/datasets").header(AUTH, bearer(token)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1003));
            mockMvc.perform(get("/api/v1/admin/data/ORDERS/rows").header(AUTH, bearer(token)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1003));
            mockMvc.perform(get("/api/v1/admin/data/ORDERS/export")
                            .param("format", "csv")
                            .header(AUTH, bearer(token)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(1003));
        }
    }

    @Test
    @DisplayName("权限：管理员与超级管理员可查看数据类型与数据")
    void adminAndSuperAdminCanAccessDataModule() throws Exception {
        for (String token : List.of(data.tokenAdmin(), data.tokenSuperAdmin())) {
            mockMvc.perform(get("/api/v1/admin/data/datasets").header(AUTH, bearer(token)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data[0].code").value("ORDERS"))
                    .andExpect(jsonPath("$.data[0].maxExportRows").value(100000));

            mockMvc.perform(get("/api/v1/admin/data/ORDERS/rows")
                            .param("page", "1")
                            .param("pageSize", "10")
                            .header(AUTH, bearer(token)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.records").isArray());
        }
    }

    @Test
    @DisplayName("元信息：用户数据不包含密码字段")
    void userDatasetDoesNotExposePassword() throws Exception {
        mockMvc.perform(get("/api/v1/admin/data/datasets").header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.code == 'USERS')].columns[*].key",
                        not(hasItem("password"))));
    }

    @Test
    @DisplayName("全数据类型：分类查询与 CSV 导出均可正常工作")
    void allDatasetsCanQueryAndExportCsv() throws Exception {
        List<String> codes = List.of("ORDERS", "USERS", "STAFF", "SERVICE_ITEMS", "PAYMENTS",
                "REFUNDS", "COMPLAINTS", "EVALUATIONS", "INCOMES", "APPOINTMENTS", "AUDIT_LOGS");
        for (String code : codes) {
            mockMvc.perform(get("/api/v1/admin/data/{dataset}/rows", code)
                            .param("page", "1")
                            .param("pageSize", "1")
                            .header(AUTH, bearer(data.tokenAdmin())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data.records").isArray());

            mockMvc.perform(get("/api/v1/admin/data/{dataset}/export", code)
                            .param("format", "csv")
                            .header(AUTH, bearer(data.tokenAdmin())))
                    .andExpect(status().isOk())
                    .andExpect(header().exists("X-Export-Count"));
        }
    }

    // ------------------------------------------------------------------
    // 2. 筛选、排序、分页与参数校验
    // ------------------------------------------------------------------

    @Test
    @DisplayName("查询：关键词+状态筛选、中文状态展示与金额格式化")
    void rowsSupportKeywordStatusAndFormatting() throws Exception {
        String orderNo = data.orderOfB().getOrderNo();
        mockMvc.perform(get("/api/v1/admin/data/ORDERS/rows")
                        .param("keyword", orderNo)
                        .param("status", "PENDING_CONFIRM")
                        .param("page", "1")
                        .param("pageSize", "10")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].orderNo").value(orderNo))
                .andExpect(jsonPath("$.data.records[0].contactName").value("用户B"))
                .andExpect(jsonPath("$.data.records[0].status").value("待确认"))
                .andExpect(jsonPath("$.data.records[0].totalAmountYuan").value(100.0));

        mockMvc.perform(get("/api/v1/admin/data/ORDERS/rows")
                        .param("keyword", orderNo)
                        .param("status", "COMPLETED")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    @DisplayName("查询：排序、分页与日期筛选")
    void rowsSupportSortingPaginationAndDateFilter() throws Exception {
        mockMvc.perform(get("/api/v1/admin/data/USERS/rows")
                        .param("sortBy", "id")
                        .param("sortOrder", "asc")
                        .param("page", "1")
                        .param("pageSize", "1")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records.length()").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(1))
                .andExpect(jsonPath("$.data.total").value(org.hamcrest.Matchers.greaterThanOrEqualTo(5)));

        mockMvc.perform(get("/api/v1/admin/data/ORDERS/rows")
                        .param("keyword", data.orderOfB().getOrderNo())
                        .param("startDate", "2000-01-01")
                        .param("endDate", "2099-12-31")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));

        mockMvc.perform(get("/api/v1/admin/data/ORDERS/rows")
                        .param("keyword", data.orderOfB().getOrderNo())
                        .param("startDate", "2099-01-01")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    @DisplayName("查询：非法排序字段、分页参数、日期范围返回 400 + 10001")
    void invalidQueryParamsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/admin/data/ORDERS/rows")
                        .param("sortBy", "drop table")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        mockMvc.perform(get("/api/v1/admin/data/ORDERS/rows")
                        .param("pageSize", "51")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        mockMvc.perform(get("/api/v1/admin/data/ORDERS/rows")
                        .param("startDate", "2026-12-31")
                        .param("endDate", "2026-01-01")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    // ------------------------------------------------------------------
    // 3. CSV / Excel 导出、命名规则与审计
    // ------------------------------------------------------------------

    @Test
    @DisplayName("CSV 导出：UTF-8 BOM、列选择、中文表头与文件名规则")
    void exportCsvContainsBomAndSelectedColumns() throws Exception {
        String orderNo = data.orderOfB().getOrderNo();
        MvcResult result = mockMvc.perform(get("/api/v1/admin/data/ORDERS/export")
                        .param("format", "csv")
                        .param("keyword", orderNo)
                        .param("columns", "orderNo,status,totalAmountYuan")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Export-Count", "1"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("filename=\"orders_")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("filename*=UTF-8''")))
                .andReturn();

        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertTrue(bytes.length > 3);
        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
        String content = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(content.contains("\uFEFF订单号,订单状态,订单金额（元）\r\n"));
        assertTrue(content.contains(orderNo + ",待确认,100.00\r\n"));
        assertTrue(result.getResponse().getContentType().startsWith("text/csv"));

        AuditLog log = latestExportLog();
        assertNotNull(log);
        assertEquals("SUCCESS", log.getResult().name());
        assertEquals(data.admin().getPhone(), log.getOperatorUsername());
        assertNotNull(log.getCreatedAt());
        assertTrue(log.getNote().contains("数据类型=订单数据(ORDERS)"));
        assertTrue(log.getNote().contains("导出数据量=1"));
        assertTrue(log.getNote().contains("格式=csv"));
        assertTrue(log.getNote().contains("关键词=" + orderNo));
        assertTrue(log.getDetail().contains("\"dataCount\":1"));
    }

    @Test
    @DisplayName("Excel 导出：合法 OOXML 压缩包、中文内容与文件名规则")
    void exportXlsxProducesValidWorkbook() throws Exception {
        String orderNo = data.orderOfB().getOrderNo();
        MvcResult result = mockMvc.perform(get("/api/v1/admin/data/ORDERS/export")
                        .param("format", "xlsx")
                        .param("keyword", orderNo)
                        .header(AUTH, bearer(data.tokenSuperAdmin())))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Export-Count", "1"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("filename=\"orders_")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString(".xlsx")))
                .andExpect(content().contentType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andReturn();

        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertTrue(bytes.length > 4);
        assertEquals('P', bytes[0]);
        assertEquals('K', bytes[1]);

        Map<String, String> entries = unzip(bytes);
        assertTrue(entries.containsKey("[Content_Types].xml"));
        assertTrue(entries.containsKey("xl/workbook.xml"));
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"));
        assertTrue(entries.get("xl/workbook.xml").contains("订单数据"));
        String sheet = entries.get("xl/worksheets/sheet1.xml");
        assertTrue(sheet.contains("订单号"));
        assertTrue(sheet.contains("订单状态"));
        assertTrue(sheet.contains(orderNo));
        assertTrue(sheet.contains("待确认"));
        assertEquals(2, countOccurrences(sheet, "<row "));

        AuditLog log = latestExportLog();
        assertNotNull(log);
        assertEquals(data.superAdmin().getPhone(), log.getOperatorUsername());
        assertTrue(log.getNote().contains("格式=xlsx"));
        assertTrue(log.getNote().contains("导出数据量=1"));
    }

    @Test
    @DisplayName("导出：非法格式、非法列与不支持的数据类型返回 400 + 10001")
    void invalidExportParamsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/admin/data/ORDERS/export")
                        .param("format", "pdf")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        mockMvc.perform(get("/api/v1/admin/data/ORDERS/export")
                        .param("format", "csv")
                        .param("columns", "notColumn")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        mockMvc.perform(get("/api/v1/admin/data/UNKNOWN/rows")
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    private AuditLog latestExportLog() {
        return auditLogRepository.findAll().stream()
                .filter(log -> "DATA".equals(log.getModule())
                        && "EXPORT".equals(log.getAction())
                        && "DATA_EXPORT".equals(log.getTargetType()))
                .reduce((first, second) -> second)
                .orElse(null);
    }

    private Map<String, String> unzip(byte[] bytes) throws Exception {
        Map<String, String> entries = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return entries;
    }

    private int countOccurrences(String text, String token) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(token, index)) >= 0) {
            count++;
            index += token.length();
        }
        return count;
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
