package com.homeservice.controller;

import com.homeservice.repository.AuditLogRepository;
import com.homeservice.support.ItemWorkflowMockDataInitializer;
import com.homeservice.support.ItemWorkflowMockDataInitializer.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 服务项目发布审核接口：草稿、提交、列表、详情、审核。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ItemWorkflowApiTest {

    private static final String AUTH = "Authorization";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ItemWorkflowMockDataInitializer mockDataInitializer;

    @Autowired
    private AuditLogRepository auditLogRepository;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    // ------------------------------------------------------------------
    // 新建草稿
    // ------------------------------------------------------------------

    @Test
    @DisplayName("新建草稿：服务人员提交合法数据，返回 DRAFT 且归属本人")
    void createDraft_validStaff_shouldReturnDraft() throws Exception {
        mockMvc.perform(post("/api/v1/service-items/drafts")
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(data.category().getId(), data.keyword() + "-新草稿", 12000)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.name").value(data.keyword() + "-新草稿"))
                .andExpect(jsonPath("$.data.ownerStaffId").isNumber());
    }

    @Test
    @DisplayName("新建草稿：缺少项目名称返回参数错误 10001")
    void createDraft_missingName_shouldReturn10001() throws Exception {
        mockMvc.perform(post("/api/v1/service-items/drafts")
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId": %d, "priceFen": 10000, "unit": "次"}
                                """.formatted(data.category().getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    @DisplayName("我的项目：未登录返回 401 + 1002，而非 403")
    void listMine_anonymous_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/service-items/mine"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("新建草稿：未登录返回 401 + 1002")
    void createDraft_anonymous_shouldReturn401() throws Exception {
        mockMvc.perform(post("/api/v1/service-items/drafts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(data.category().getId(), data.keyword() + "-匿名", 10000)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("新建草稿：普通用户无服务人员角色，返回 403 + 1003")
    void createDraft_normalUser_shouldReturn403() throws Exception {
        mockMvc.perform(post("/api/v1/service-items/drafts")
                        .header(AUTH, bearer(data.tokenUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(data.category().getId(), data.keyword() + "-越权", 10000)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    // ------------------------------------------------------------------
    // 修改草稿
    // ------------------------------------------------------------------

    @Test
    @DisplayName("修改草稿：归属服务人员可修改草稿内容")
    void updateDraft_owner_shouldUpdate() throws Exception {
        mockMvc.perform(put("/api/v1/service-items/{id}", data.draft().getId())
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(data.category().getId(), data.keyword() + "-草稿改", 15000)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.name").value(data.keyword() + "-草稿改"))
                .andExpect(jsonPath("$.data.priceFen").value(15000))
                .andExpect(jsonPath("$.data.status").value("DRAFT"));
    }

    @Test
    @DisplayName("修改草稿：缺少单价返回参数错误 10001")
    void updateDraft_missingPrice_shouldReturn10001() throws Exception {
        mockMvc.perform(put("/api/v1/service-items/{id}", data.draft().getId())
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId": %d, "name": "改价草稿", "unit": "次"}
                                """.formatted(data.category().getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("修改草稿：未登录返回 401 + 1002")
    void updateDraft_anonymous_shouldReturn401() throws Exception {
        mockMvc.perform(put("/api/v1/service-items/{id}", data.draft().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(data.category().getId(), data.keyword() + "-匿名改", 10000)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("修改草稿：其他服务人员修改返回 403 + 1003")
    void updateDraft_otherStaff_shouldReturn403() throws Exception {
        mockMvc.perform(put("/api/v1/service-items/{id}", data.draft().getId())
                        .header(AUTH, bearer(data.tokenStaff2()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(data.category().getId(), data.keyword() + "-抢改", 10000)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("修改草稿：已上架项目不允许修改，返回 409 + 2001")
    void updateDraft_onSale_shouldReturn2001() throws Exception {
        mockMvc.perform(put("/api/v1/service-items/{id}", data.onSaleOld().getId())
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(itemBody(data.category().getId(), data.keyword() + "-改上架", 10000)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(2001));
    }

    // ------------------------------------------------------------------
    // 提交审核
    // ------------------------------------------------------------------

    @Test
    @DisplayName("提交审核：草稿提交后进入待审核")
    void submit_draft_shouldBecomePending() throws Exception {
        mockMvc.perform(post("/api/v1/service-items/{id}/submission", data.draft().getId())
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.submittedAt").exists());
    }

    @Test
    @DisplayName("提交审核：已上架项目再次提交返回 409 + 2001")
    void submit_onSale_shouldReturn2001() throws Exception {
        mockMvc.perform(post("/api/v1/service-items/{id}/submission", data.onSaleOld().getId())
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    @DisplayName("提交审核：未登录返回 401 + 1002")
    void submit_anonymous_shouldReturn401() throws Exception {
        mockMvc.perform(post("/api/v1/service-items/{id}/submission", data.draft().getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("提交审核：其他服务人员越权提交返回 403 + 1003")
    void submit_otherStaff_shouldReturn403() throws Exception {
        mockMvc.perform(post("/api/v1/service-items/{id}/submission", data.draft().getId())
                        .header(AUTH, bearer(data.tokenStaff2())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    // ------------------------------------------------------------------
    // 公开列表与详情
    // ------------------------------------------------------------------

    @Test
    @DisplayName("公开列表：仅返回上架项目，按最新发布排序")
    void publicList_shouldReturnOnSaleOnlyAndLatestFirst() throws Exception {
        mockMvc.perform(get("/api/v1/service-items")
                        .param("keyword", data.keyword())
                        .param("categoryId", data.category().getId().toString())
                        .param("page", "1")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records[0].status").value("ON_SALE"))
                .andExpect(jsonPath("$.data.records[1].status").value("ON_SALE"))
                .andExpect(jsonPath("$.data.records[0].id").value(data.onSaleNew().getId()))
                .andExpect(jsonPath("$.data.records[1].id").value(data.onSaleOld().getId()));
    }

    @Test
    @DisplayName("公开列表：分页参数非法返回参数错误 10001")
    void publicList_invalidPageSize_shouldReturn10001() throws Exception {
        mockMvc.perform(get("/api/v1/service-items").param("pageSize", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("公开详情：上架项目可查看")
    void publicDetail_onSale_shouldReturnItem() throws Exception {
        mockMvc.perform(get("/api/v1/service-items/{id}", data.onSaleOld().getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(data.onSaleOld().getId()))
                .andExpect(jsonPath("$.data.status").value("ON_SALE"));
    }

    @Test
    @DisplayName("公开详情：草稿不出现在公开接口，返回 404 + 60003")
    void publicDetail_draft_shouldReturn404() throws Exception {
        mockMvc.perform(get("/api/v1/service-items/{id}", data.draft().getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(60003));
    }

    // ------------------------------------------------------------------
    // 管理员待审列表
    // ------------------------------------------------------------------

    @Test
    @DisplayName("待审列表：管理员仅看到待审核项目")
    void pendingList_admin_shouldReturnPendingOnly() throws Exception {
        mockMvc.perform(get("/api/v1/admin/service-items/pending")
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .param("keyword", data.keyword())
                        .param("page", "1")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(data.pending().getId()))
                .andExpect(jsonPath("$.data.records[0].status").value("PENDING_REVIEW"));
    }

    @Test
    @DisplayName("待审列表：分页参数非法返回参数错误 10001")
    void pendingList_invalidPage_shouldReturn10001() throws Exception {
        mockMvc.perform(get("/api/v1/admin/service-items/pending")
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("待审列表：未登录返回 401 + 1002")
    void pendingList_anonymous_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/service-items/pending"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("待审列表：普通用户返回 403 + 1003")
    void pendingList_normalUser_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/admin/service-items/pending")
                        .header(AUTH, bearer(data.tokenUser())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    // ------------------------------------------------------------------
    // 审核通过 / 驳回
    // ------------------------------------------------------------------

    @Test
    @DisplayName("审核通过：待审核项目上架并写入审计日志")
    void approve_pending_shouldPublishAndAudit() throws Exception {
        long before = auditCount(data.pending().getId());

        mockMvc.perform(post("/api/v1/admin/service-items/{id}/approval", data.pending().getId())
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("ON_SALE"))
                .andExpect(jsonPath("$.data.reviewedAt").exists());

        assertThat(auditCount(data.pending().getId())).isEqualTo(before + 1);
    }

    @Test
    @DisplayName("审核通过：草稿状态不允许审核，返回 409 + 2001")
    void approve_draft_shouldReturn2001() throws Exception {
        mockMvc.perform(post("/api/v1/admin/service-items/{id}/approval", data.draft().getId())
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    @DisplayName("审核通过：未登录返回 401 + 1002")
    void approve_anonymous_shouldReturn401() throws Exception {
        mockMvc.perform(post("/api/v1/admin/service-items/{id}/approval", data.pending().getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("审核通过：普通用户返回 403 + 1003")
    void approve_normalUser_shouldReturn403() throws Exception {
        mockMvc.perform(post("/api/v1/admin/service-items/{id}/approval", data.pending().getId())
                        .header(AUTH, bearer(data.tokenUser())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("审核驳回：理由为空返回参数错误 10001")
    void reject_blankReason_shouldReturn10001() throws Exception {
        mockMvc.perform(post("/api/v1/admin/service-items/{id}/rejection", data.pending().getId())
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("审核驳回：待审核项目被驳回并记录理由与审计日志")
    void reject_pending_shouldRejectAndAudit() throws Exception {
        long before = auditCount(data.pending().getId());

        mockMvc.perform(post("/api/v1/admin/service-items/{id}/rejection", data.pending().getId())
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"封面图不清晰\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectReason").value("封面图不清晰"));

        assertThat(auditCount(data.pending().getId())).isEqualTo(before + 1);
    }

    @Test
    @DisplayName("审核驳回：已上架项目不允许驳回，返回 409 + 2001")
    void reject_onSale_shouldReturn2001() throws Exception {
        mockMvc.perform(post("/api/v1/admin/service-items/{id}/rejection", data.onSaleOld().getId())
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"已上架\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    @DisplayName("审核驳回：未登录返回 401 + 1002")
    void reject_anonymous_shouldReturn401() throws Exception {
        mockMvc.perform(post("/api/v1/admin/service-items/{id}/rejection", data.pending().getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"匿名\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("审核驳回：普通用户返回 403 + 1003")
    void reject_normalUser_shouldReturn403() throws Exception {
        mockMvc.perform(post("/api/v1/admin/service-items/{id}/rejection", data.pending().getId())
                        .header(AUTH, bearer(data.tokenUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"越权\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    private String itemBody(Long categoryId, String name, int priceFen) {
        return """
                {
                  "categoryId": %d,
                  "name": "%s",
                  "summary": "接口测试卖点",
                  "priceFen": %d,
                  "unit": "次",
                  "durationMinutes": 60,
                  "description": "接口测试描述"
                }
                """.formatted(categoryId, name, priceFen);
    }

    private long auditCount(Long itemId) {
        return auditLogRepository.findAll().stream()
                .filter(log -> itemId.equals(log.getTargetId()))
                .count();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
