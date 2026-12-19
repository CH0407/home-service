package com.homeservice.controller;

import com.homeservice.support.ServiceOrderMockDataInitializer;
import com.homeservice.support.ServiceOrderMockDataInitializer.Fixtures;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 取消费阶梯规则、取消自动退款与预约时限校验。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderCancelRefundApiTest {

    private static final String AUTH = "Authorization";
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ServiceOrderMockDataInitializer mockDataInitializer;

    @Autowired
    private EntityManager entityManager;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    // ------------------------------------------------------------------
    // 预约时限
    // ------------------------------------------------------------------

    @Test
    @DisplayName("下单：距服务开始不足 2 小时返回 80002")
    void create_withinMinLead_shouldReturn80002() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(null, LocalDateTime.now().plusMinutes(30), 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("下单：超过 14 天返回 80002")
    void create_beyondAdvanceDays_shouldReturn80002() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(null, LocalDateTime.now().plusDays(16).withNano(0), 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("改约：距服务开始不足 4 小时不可自助改约，返回 80002")
    void reschedule_withinCutoff_shouldReturn80002() throws Exception {
        Long orderId = createOrder(null, slotAfterHours(3), 1);

        mockMvc.perform(patch("/api/v1/orders/{id}/service-time", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"%s\"}".formatted(slotAfterHours(50).format(ISO))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("不可自助改约")));
    }

    @Test
    @DisplayName("改约：新时间超过 14 天返回 80002")
    void reschedule_beyondAdvanceDays_shouldReturn80002() throws Exception {
        Long orderId = createOrder(null, slotAfterHours(30), 1);

        mockMvc.perform(patch("/api/v1/orders/{id}/service-time", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"%s\"}"
                                .formatted(LocalDateTime.now().plusDays(16).withNano(0).format(ISO))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    // ------------------------------------------------------------------
    // 取消费与自动退款
    // ------------------------------------------------------------------

    @Test
    @DisplayName("取消：距开始 24 小时以上全额退款，生成退款单")
    void cancel_outsideFreeWindow_shouldRefundAll() throws Exception {
        Long orderId = paidConfirmedOrder(slotAfterHours(30), 1);

        mockMvc.perform(get("/api/v1/orders/{id}/cancellation-quote", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancelFeeFen").value(0))
                .andExpect(jsonPath("$.data.refundableFen").value(10000));

        mockMvc.perform(post("/api/v1/orders/{id}/cancellations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"行程变化\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelFeeFen").value(0))
                .andExpect(jsonPath("$.data.refundedFen").value(10000));

        mockMvc.perform(get("/api/v1/orders/{id}/refunds", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].amountFen").value(10000))
                .andExpect(jsonPath("$.data[0].status").value("SUCCESS"));
    }

    @Test
    @DisplayName("取消：距开始不足 24 小时扣 10%，退款 90%")
    void cancel_withinFreeWindow_shouldChargeTenPercent() throws Exception {
        Long orderId = paidConfirmedOrder(slotAfterHours(5), 1);

        mockMvc.perform(post("/api/v1/orders/{id}/cancellations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"临时有事\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancelFeeFen").value(1000))
                .andExpect(jsonPath("$.data.refundedFen").value(9000));
    }

    @Test
    @DisplayName("取消：取消费单笔封顶 50 元")
    void cancel_feeShouldBeCapped() throws Exception {
        data.onSale().setPriceFen(12000);
        Long orderId = paidConfirmedOrder(slotAfterHours(5), 5);

        mockMvc.perform(post("/api/v1/orders/{id}/cancellations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"临时有事\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancelFeeFen").value(5000))
                .andExpect(jsonPath("$.data.refundedFen").value(55000));
    }

    @Test
    @DisplayName("退款记录：非本人订单返回 80005")
    void refunds_otherCustomer_shouldReturn80005() throws Exception {
        Long orderId = paidConfirmedOrder(slotAfterHours(30), 1);

        mockMvc.perform(get("/api/v1/orders/{id}/refunds", orderId)
                        .header(AUTH, bearer(data.tokenCustomer2())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(80005));
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    /** 未来第 hours 小时整点时段（30 分钟对齐，避免跨过 2 小时下限）。 */
    private LocalDateTime slotAfterHours(long hours) {
        return LocalDateTime.now().plusHours(hours)
                .withMinute(0).withSecond(0).withNano(0);
    }

    private Long paidConfirmedOrder(LocalDateTime startAt, int quantity) throws Exception {
        Long orderId = createOrder(data.staff1().getId(), startAt, quantity);
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"MOCK\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));
        entityManager.flush();
        entityManager.clear();
        return orderId;
    }

    private Long createOrder(Long staffId, LocalDateTime startAt, int quantity) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(staffId, startAt, quantity)))
                .andExpect(status().isOk())
                .andReturn();
        Number id = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.data.id");
        return id.longValue();
    }

    private String orderBody(Long staffId, LocalDateTime startAt, int quantity) {
        return """
                {
                  "itemId": %d,
                  "quantity": %d,
                  "staffId": %s,
                  "contactName": "测试客户",
                  "contactPhone": "13800000000",
                  "addressText": "上海市测试路 1 号",
                  "serviceStartAt": "%s",
                  "remark": "取消费规则测试"
                }
                """.formatted(data.onSale().getId(), quantity, staffId == null ? "null" : staffId,
                startAt.format(ISO));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
