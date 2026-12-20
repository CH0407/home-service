package com.homeservice.controller;

import com.homeservice.entity.Appointment;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.AppointmentStatus;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.repository.AppointmentRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.support.ServiceOrderMockDataInitializer;
import com.homeservice.support.ServiceOrderMockDataInitializer.Fixtures;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 预约转订单接口：补选项目、可选人员、状态回写与下单规则校验。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AppointmentConvertApiTest {

    private static final String AUTH = "Authorization";
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ServiceOrderMockDataInitializer mockDataInitializer;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private ServiceItemRepository itemRepository;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    @Test
    @DisplayName("转订单：沿用预约项目与地址，成功后预约置为已转订单并回写订单 ID")
    void convert_defaultItem_shouldCreatePendingOrder() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());
        LocalDateTime startAt = mockDataInitializer.futureSlot();

        MvcResult result = mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"%s\"}".formatted(startAt.format(ISO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.appointmentId").value(appointmentId))
                .andExpect(jsonPath("$.data.status").value("CONVERTED"))
                .andExpect(jsonPath("$.data.orderId").isNumber())
                .andExpect(jsonPath("$.data.orderNo").isNotEmpty())
                .andReturn();
        Long orderId = ((Number) com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(), "$.data.orderId")).longValue();

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_CONFIRM"))
                .andExpect(jsonPath("$.data.itemId").value(data.onSale().getId()))
                .andExpect(jsonPath("$.data.totalAmountFen").value(10000))
                .andExpect(jsonPath("$.data.staffId").isEmpty())
                .andExpect(jsonPath("$.data.contactName").value("预约测试客户"))
                .andExpect(jsonPath("$.data.addressText").value("上海市预约路 1 号"))
                .andExpect(jsonPath("$.data.remark").value("预约备注"));

        mockMvc.perform(get("/api/v1/appointments/{id}", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONVERTED"))
                .andExpect(jsonPath("$.data.orderId").value(orderId));
    }

    @Test
    @DisplayName("转订单：上门时间日期与预约日期不一致时返回 130003")
    void convert_dateMismatch_shouldReturn130003() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());
        LocalDateTime otherDay = mockDataInitializer.futureSlot().plusDays(1);

        mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"%s\"}".formatted(otherDay.format(ISO))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(130003));
    }

    @Test
    @DisplayName("转订单：允许在转换时补选服务项目，订单按新项目价格与名称生成")
    void convert_withAnotherItem_shouldUseSelectedItem() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());
        Long newItemId = createOnSaleItem("补选项目", 25000);

        mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"itemId":%d,"serviceStartAt":"%s"}
                                """.formatted(newItemId, mockDataInitializer.futureSlot().format(ISO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONVERTED"));

        Appointment appointment = appointmentRepository.findById(appointmentId).orElseThrow();
        Long orderId = appointment.getOrderId();
        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemId").value(newItemId))
                .andExpect(jsonPath("$.data.itemNameSnapshot").value("补选项目"))
                .andExpect(jsonPath("$.data.totalAmountFen").value(25000));
        assertThat(appointment.getItemId()).isEqualTo(newItemId);
        assertThat(appointment.getItemNameSnapshot()).isEqualTo("补选项目");
    }

    @Test
    @DisplayName("转订单：可选指派服务人员，订单直接带上 staffId")
    void convert_withStaff_shouldAssignStaff() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());

        MvcResult result = mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"staffId":%d,"serviceStartAt":"%s"}
                                """.formatted(data.staff1().getId(),
                                mockDataInitializer.futureSlot().format(ISO))))
                .andExpect(status().isOk())
                .andReturn();
        Long orderId = ((Number) com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(), "$.data.orderId")).longValue();

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.staffId").value(data.staff1().getId()));
    }

    @Test
    @DisplayName("转订单：同一预约重复转换返回 130002")
    void convert_twice_shouldReturn130002() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());
        String body = "{\"serviceStartAt\":\"%s\"}".formatted(mockDataInitializer.futureSlot().format(ISO));

        mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(130002));
    }

    @Test
    @DisplayName("转订单：他人预约返回 130001")
    void convert_otherCustomerAppointment_shouldReturn130001() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());

        mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer2()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"%s\"}".formatted(
                                mockDataInitializer.futureSlot().format(ISO))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(130001));
    }

    @Test
    @DisplayName("转订单：上门时间超过 14 天返回 80002，且预约保持待确认")
    void convert_outsideBookingWindow_shouldReturn80002() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());
        LocalDateTime farFuture = LocalDateTime.now().plusDays(20).withHour(10).withMinute(0)
                .withSecond(0).withNano(0);

        mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"%s\"}".formatted(farFuture.format(ISO))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));

        Appointment appointment = appointmentRepository.findById(appointmentId).orElseThrow();
        assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.PENDING_CONFIRM);
        assertThat(appointment.getOrderId()).isNull();
    }

    @Test
    @DisplayName("转订单：上门时间为空返回参数错误 10001")
    void convert_withoutServiceStartAt_shouldReturn10001() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());

        mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("转订单：已取消预约转换返回 130002")
    void convert_cancelledAppointment_shouldReturn130002() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());
        Appointment appointment = appointmentRepository.findById(appointmentId).orElseThrow();
        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointmentRepository.saveAndFlush(appointment);

        mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"%s\"}".formatted(
                                mockDataInitializer.futureSlot().format(ISO))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(130002));
    }

    @Test
    @DisplayName("已转订单的预约不可修改或删除，返回 130002")
    void convertedAppointment_shouldLockUpdateAndDelete() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());
        mockMvc.perform(post("/api/v1/appointments/{id}/convert", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"%s\"}".formatted(
                                mockDataInitializer.futureSlot().format(ISO))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/appointments/{id}", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentBody(data.onSale().getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(130002));

        mockMvc.perform(delete("/api/v1/appointments/{id}", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(130002));
    }

    @Test
    @DisplayName("预约创建：过去日期与超过 14 天的日期均返回 10001")
    void createAppointment_shouldRejectInvalidServiceDate() throws Exception {
        mockMvc.perform(post("/api/v1/appointments")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentBody(data.onSale().getId(), LocalDate.now().minusDays(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        mockMvc.perform(post("/api/v1/appointments")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentBody(data.onSale().getId(), LocalDate.now().plusDays(15))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("预约修改：改为过去日期或超过 14 天的日期均返回 10001")
    void updateAppointment_shouldRejectInvalidServiceDate() throws Exception {
        Long appointmentId = createAppointment(data.tokenCustomer1(), data.onSale().getId());

        mockMvc.perform(put("/api/v1/appointments/{id}", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentBody(data.onSale().getId(), LocalDate.now().minusDays(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        mockMvc.perform(put("/api/v1/appointments/{id}", appointmentId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentBody(data.onSale().getId(), LocalDate.now().plusDays(15))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    // ------------------------------------------------------------------
    // 辅助方法
    // ------------------------------------------------------------------

    private Long createAppointment(String token, Long itemId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/appointments")
                        .header(AUTH, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(appointmentBody(itemId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING_CONFIRM"))
                .andReturn();
        Number id = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.data.id");
        return id.longValue();
    }

    private String appointmentBody(Long itemId) {
        return appointmentBody(itemId, mockDataInitializer.futureSlot().toLocalDate());
    }

    private String appointmentBody(Long itemId, LocalDate serviceDate) {
        return """
                {
                  "itemId": %d,
                  "serviceDate": "%s",
                  "timeSlot": "上午（08:00-12:00）",
                  "customerName": "预约测试客户",
                  "customerPhone": "13800000000",
                  "address": "上海市预约路 1 号",
                  "note": "预约备注"
                }
                """.formatted(itemId, serviceDate);
    }

    private Long createOnSaleItem(String name, int priceFen) {
        ServiceItem item = new ServiceItem();
        item.setCategoryId(data.category().getId());
        item.setName(name);
        item.setSummary("预约转订单补选项目");
        item.setPriceFen(priceFen);
        item.setUnit("次");
        item.setDurationMinutes(60);
        item.setStatus(ServiceItemStatus.ON_SALE);
        item.setSalesCount(0);
        Long id = itemRepository.save(item).getId();
        return id;
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
