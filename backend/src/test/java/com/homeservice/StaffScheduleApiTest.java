package com.homeservice;

import com.homeservice.repository.StaffScheduleRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 排班接口：本人维护、公开可约时段、下单时段校验。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StaffScheduleApiTest {

    private static final String AUTH = "Authorization";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ServiceOrderMockDataInitializer mockDataInitializer;

    @Autowired
    private StaffScheduleRepository scheduleRepository;

    private Fixtures data;
    private LocalDate day;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
        day = LocalDate.now().plusDays(1);
        // 排班用例需要从空白排班开始，清理夹具预置的全天班次
        scheduleRepository.deleteAll(scheduleRepository.findByStaffIdAndWorkDateBetweenOrderByWorkDateAscStartTimeAsc(
                data.staff1().getId(), LocalDate.now(), LocalDate.now().plusDays(15)));
    }

    @Test
    @DisplayName("服务人员新增排班后可查询到")
    void staffCanCreateOwnSchedule() throws Exception {
        createSchedule();

        assertThat(scheduleRepository.findByStaffIdAndWorkDateOrderByStartTimeAsc(
                data.staff1().getId(), day)).hasSize(1);
    }

    @Test
    @DisplayName("公开可约时段：排班窗口按 30 分钟切分")
    void publicSlotsShouldBeSplit() throws Exception {
        createSchedule();

        mockMvc.perform(get("/api/v1/staff/{id}/slots", data.staff1().getId())
                        .param("date", day.toString())
                        .param("itemId", data.onSale().getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(5))
                .andExpect(jsonPath("$.data[0].available").value(true));
    }

    @Test
    @DisplayName("客户在排班窗口内选人下单成功，同一人员同一时段再下单返回 80002")
    void orderWithinWindowThenConflict() throws Exception {
        createSchedule();
        createOrder(data.staff1().getId(), "10:00:00");

        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer2()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(data.staff1().getId(), "10:00:00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("超出排班窗口下单返回 80002")
    void orderOutsideWindowRejected() throws Exception {
        createSchedule();

        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(data.staff1().getId(), "20:00:00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("删除排班后公开时段为空")
    void deleteScheduleThenNoSlots() throws Exception {
        Long scheduleId = createSchedule();

        mockMvc.perform(delete("/api/v1/staff-schedules/me/{id}", scheduleId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/staff/{id}/slots", data.staff1().getId())
                        .param("date", day.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    @DisplayName("重叠排班被拒绝：400 + 10001")
    void overlappingScheduleRejected() throws Exception {
        createSchedule();

        mockMvc.perform(post("/api/v1/staff-schedules/me")
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleBody("10:00:00", "14:00:00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    private Long createSchedule() throws Exception {
        String response = mockMvc.perform(post("/api/v1/staff-schedules/me")
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleBody("09:00:00", "12:00:00")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return Long.valueOf(com.jayway.jsonpath.JsonPath.read(response, "$.data.id").toString());
    }

    @Test
    @DisplayName("客户下单：服务人员当日未排班时拒绝，返回 80002")
    void orderWithoutSchedule_shouldReturn80002() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(data.staff1().getId(), "10:00")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    private String scheduleBody(String start, String end) {
        return """
                {"workDate":"%s","startTime":"%s","endTime":"%s"}
                """.formatted(day, start, end);
    }

    private String orderBody(Long staffId, String time) {
        return """
                {
                  "itemId": %d,
                  "staffId": %d,
                  "quantity": 1,
                  "contactName": "排班客户",
                  "contactPhone": "13800001111",
                  "addressText": "排班测试地址",
                  "serviceStartAt": "%sT%s"
                }
                """.formatted(data.onSale().getId(), staffId, day, time);
    }

    private void createOrder(Long staffId, String time) throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(staffId, time)))
                .andExpect(status().isOk());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
