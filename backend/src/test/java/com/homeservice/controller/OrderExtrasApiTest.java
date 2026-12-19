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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 取消试算、支付与评价接口。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderExtrasApiTest {

    private static final String AUTH = "Authorization";
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final String CALLBACK_SECRET = "dev-only-change-me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ServiceOrderMockDataInitializer mockDataInitializer;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    @Test
    @DisplayName("取消试算：未支付的待确认订单可取消、取消费 0、无可退金额")
    void cancelQuote_pending_shouldBeCancellable() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.staff1().getId());

        mockMvc.perform(get("/api/v1/orders/{id}/cancellation-quote", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancellable").value(true))
                .andExpect(jsonPath("$.data.cancelFeeFen").value(0))
                .andExpect(jsonPath("$.data.refundableFen").value(0));
    }

    @Test
    @DisplayName("取消订单：已确认且服务已开始返回 80002")
    void cancel_startedConfirmed_shouldReturn80002() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.staff1().getId());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());

        jdbcTemplate.update("update service_order set service_start_at = ? where id = ?",
                LocalDateTime.now().minusHours(1), orderId);
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/api/v1/orders/{id}/cancellations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"服务已开始\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("支付：MOCK 渠道直接成功，重复支付返回 150002")
    void payment_mock_shouldSucceedAndRejectDuplicate() throws Exception {
        Long orderId = confirmedOrder();

        mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"MOCK\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andExpect(jsonPath("$.data.amountFen").value(10000));

        mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"MOCK\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(150002));
    }

    @Test
    @DisplayName("支付：非买家不能支付，管理员禁止支付")
    void payment_notOwner_shouldReturn403() throws Exception {
        Long orderId = confirmedOrder();

        mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenCustomer2()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"MOCK\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(80005));

        mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"MOCK\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("支付回调：验签成功且重复回调幂等")
    void paymentCallback_shouldVerifyAndBeIdempotent() throws Exception {
        Long orderId = confirmedOrder();
        MvcResult result = mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"MOCK\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"))
                .andReturn();
        String paymentNo = com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(), "$.data.paymentNo");
        String payload = paymentNo + "|WX-0001|10000|SUCCESS";
        String sign = hmac(payload);
        String body = """
                {"paymentNo":"%s","externalTradeNo":"WX-0001","amountFen":10000,
                 "status":"SUCCESS","sign":"%s"}
                """.formatted(paymentNo, sign);

        mockMvc.perform(post("/api/v1/payments/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));

        mockMvc.perform(post("/api/v1/payments/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));
    }

    @Test
    @DisplayName("评价：已完成订单可评一次，重复评价返回 140001")
    void evaluation_completedOrder_shouldCreateOnce() throws Exception {
        Long orderId = confirmedOrder();
        payMock(orderId);
        mockMvc.perform(post("/api/v1/orders/{id}/start", orderId)
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photos\":[\"/uploads/service-1.jpg\"]}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/orders/{id}/completion", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/orders/{id}/completion", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/orders/{id}/evaluations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"content\":\"服务很好\",\"anonymous\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rating").value(5));

        mockMvc.perform(post("/api/v1/orders/{id}/evaluations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(140001));

        mockMvc.perform(get("/api/v1/staff/{id}/evaluations", data.staff1().getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].rating").value(5))
                .andExpect(jsonPath("$.data.records[0].contactPhone").doesNotExist())
                .andExpect(jsonPath("$.data.records[0].addressText").doesNotExist());
    }

    @Test
    @DisplayName("评价：未完成订单返回 140002")
    void evaluation_notCompleted_shouldReturn140002() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.staff1().getId());

        mockMvc.perform(post("/api/v1/orders/{id}/evaluations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(140002));
    }

    private Long confirmedOrder() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.staff1().getId());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        return orderId;
    }

    private void payMock(Long orderId) throws Exception {
        mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"MOCK\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("支付：未配置真实渠道时明确拒绝，不生成虚假待支付单")
    void payment_unconfiguredChannel_shouldReturn150005() throws Exception {
        Long orderId = confirmedOrder();

        mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"WECHAT\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(150005));
    }

    private Long createOrder(String token, Long staffId) throws Exception {
        String body = """
                {
                  "itemId": %d,
                  "quantity": 1,
                  "staffId": %d,
                  "contactName": "测试客户",
                  "contactPhone": "13800000000",
                  "addressText": "上海市测试路 1 号",
                  "serviceStartAt": "%s",
                  "remark": "接口测试"
                }
                """.formatted(data.onSale().getId(), staffId,
                mockDataInitializer.futureSlot().format(ISO));
        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        Number id = com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(), "$.data.id");
        return id.longValue();
    }

    private String hmac(String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(CALLBACK_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
