package com.homeservice.controller;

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

import java.time.format.DateTimeFormatter;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 客户地址簿接口：增删改查、默认地址唯一、归属隔离与参数校验。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AddressApiTest {

    private static final String AUTH = "Authorization";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ServiceOrderMockDataInitializer mockDataInitializer;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    @Test
    @DisplayName("新增地址：第一条自动设为默认，后续可显式设为默认并顶替旧默认")
    void create_shouldKeepSingleDefault() throws Exception {
        Long firstId = createAddress(data.tokenCustomer1(), "张三", "上海市浦东新区", "张江路 1 号", false);
        mockMvc.perform(get("/api/v1/addresses")
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].isDefault").value(true));

        Long secondId = createAddress(data.tokenCustomer1(), "李四", "上海市徐汇区", "漕溪路 8 号", true);
        mockMvc.perform(get("/api/v1/addresses")
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].id").value(secondId))
                .andExpect(jsonPath("$.data[0].isDefault").value(true))
                .andExpect(jsonPath("$.data[1].id").value(firstId))
                .andExpect(jsonPath("$.data[1].isDefault").value(false));
    }

    @Test
    @DisplayName("设为默认：切换后原默认地址取消默认")
    void setDefault_shouldSwitchDefault() throws Exception {
        Long firstId = createAddress(data.tokenCustomer1(), "张三", "上海市浦东新区", "张江路 1 号", false);
        Long secondId = createAddress(data.tokenCustomer1(), "李四", "上海市徐汇区", "漕溪路 8 号", true);

        mockMvc.perform(patch("/api/v1/addresses/{id}/default", firstId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(firstId))
                .andExpect(jsonPath("$.data.isDefault").value(true));

        mockMvc.perform(get("/api/v1/addresses")
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(firstId))
                .andExpect(jsonPath("$.data[0].isDefault").value(true))
                .andExpect(jsonPath("$.data[1].id").value(secondId))
                .andExpect(jsonPath("$.data[1].isDefault").value(false));
    }

    @Test
    @DisplayName("修改地址：仅本人可改，他人修改返回 40400")
    void update_shouldEnforceOwnership() throws Exception {
        Long addressId = createAddress(data.tokenCustomer1(), "张三", "上海市浦东新区", "张江路 1 号", false);

        mockMvc.perform(put("/api/v1/addresses/{id}", addressId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressBody("张三丰", "上海市浦东新区", "张江路 100 号", false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contactName").value("张三丰"))
                .andExpect(jsonPath("$.data.detail").value("张江路 100 号"));

        mockMvc.perform(put("/api/v1/addresses/{id}", addressId)
                        .header(AUTH, bearer(data.tokenCustomer2()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressBody("越权", "上海市", "越权地址", false)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
    }

    @Test
    @DisplayName("删除地址：删除默认地址后自动把剩余第一条提升为默认")
    void delete_defaultAddress_shouldPromoteRemaining() throws Exception {
        Long firstId = createAddress(data.tokenCustomer1(), "张三", "上海市浦东新区", "张江路 1 号", false);
        Long secondId = createAddress(data.tokenCustomer1(), "李四", "上海市徐汇区", "漕溪路 8 号", true);

        mockMvc.perform(delete("/api/v1/addresses/{id}", secondId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/v1/addresses")
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(firstId))
                .andExpect(jsonPath("$.data[0].isDefault").value(true));
    }

    @Test
    @DisplayName("删除地址：他人地址返回 40400")
    void delete_otherCustomerAddress_shouldReturn40400() throws Exception {
        Long addressId = createAddress(data.tokenCustomer1(), "张三", "上海市浦东新区", "张江路 1 号", false);

        mockMvc.perform(delete("/api/v1/addresses/{id}", addressId)
                        .header(AUTH, bearer(data.tokenCustomer2())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
    }

    @Test
    @DisplayName("删除地址：已被订单引用的地址禁止删除，返回 160001")
    void delete_referencedByOrder_shouldReturn160001() throws Exception {
        Long addressId = createAddress(data.tokenCustomer1(), "张三", "上海市浦东新区", "张江路 1 号", false);
        String orderBody = """
                {"itemId":%d,"quantity":1,"staffId":%d,"contactName":"张三","contactPhone":"13800138000",
                 "addressText":"上海市浦东新区 张江路 1 号","addressId":%d,"serviceStartAt":"%s"}
                """.formatted(data.onSale().getId(), data.staff1().getId(), addressId,
                mockDataInitializer.futureSlot().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/addresses/{id}", addressId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(160001));
    }

    @Test
    @DisplayName("新增地址：手机号或联系人非法返回 10001")
    void create_invalidPayload_shouldReturn10001() throws Exception {
        mockMvc.perform(post("/api/v1/addresses")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"contactName":"张三","contactPhone":"123","region":"上海市","detail":"某路 1 号"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));

        mockMvc.perform(post("/api/v1/addresses")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"contactName":" ","contactPhone":"13800138000","region":"上海市","detail":"某路 1 号"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    // ------------------------------------------------------------------
    // 辅助方法
    // ------------------------------------------------------------------

    private Long createAddress(String token, String contactName, String region, String detail,
                               boolean isDefault) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/addresses")
                        .header(AUTH, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addressBody(contactName, region, detail, isDefault)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        Number id = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.data.id");
        return id.longValue();
    }

    private String addressBody(String contactName, String region, String detail, boolean isDefault) {
        return """
                {"contactName":"%s","contactPhone":"13800138000","region":"%s","detail":"%s",
                 "isDefault":%s,"remark":"家"}
                """.formatted(contactName, region, detail, isDefault);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
