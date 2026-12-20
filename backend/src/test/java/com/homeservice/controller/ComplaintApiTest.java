package com.homeservice.controller;

import com.homeservice.entity.SysPermission;
import com.homeservice.entity.SysUser;
import com.homeservice.entity.SysUserPermission;
import com.homeservice.entity.SysUserPermissionId;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.entity.enums.UserStatus;
import com.homeservice.repository.SysPermissionRepository;
import com.homeservice.repository.SysUserPermissionRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.repository.UserCouponRepository;
import com.homeservice.security.JwtService;
import com.homeservice.support.ServiceOrderMockDataInitializer;
import com.homeservice.support.ServiceOrderMockDataInitializer.Fixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 投诉工单接口：客户对已完成订单提交投诉，客服记录解决方案与补偿方式（红包 / 优惠券）。
 *
 * <p>已完成订单不允许退款，售后统一走投诉闭环，因此这里同时校验投诉的准入条件。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ComplaintApiTest {

    private static final String AUTH = "Authorization";
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ServiceOrderMockDataInitializer mockDataInitializer;

    @Autowired
    private SysPermissionRepository permissionRepository;

    @Autowired
    private SysUserPermissionRepository userPermissionRepository;

    @Autowired
    private SysUserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserCouponRepository couponRepository;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
        grant("complaint:view", "查看投诉工单", "菜单", data.admin());
        grant("complaint:handle", "处理投诉工单", "操作", data.admin());
    }

    // ------------------------------------------------------------------
    // 客户提交投诉
    // ------------------------------------------------------------------

    @Test
    @DisplayName("投诉：已完成订单可提交，初始为待处理且不支持退款")
    void create_completedOrder_shouldBePending() throws Exception {
        Long orderId = completedOrder();

        mockMvc.perform(post("/api/v1/orders/{id}/complaints", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(complaintBody("SERVICE_QUALITY", "厨房台面没有擦干净", "/uploads/c1.jpg")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.compensationType").value("NONE"))
                .andExpect(jsonPath("$.data.staffId").value(data.staff1().getId()))
                .andExpect(jsonPath("$.data.images.length()").value(1));
    }

    @Test
    @DisplayName("投诉：未完成订单不能投诉，返回 80002")
    void create_pendingOrder_shouldReturn80002() throws Exception {
        Long orderId = createOrder();

        mockMvc.perform(post("/api/v1/orders/{id}/complaints", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(complaintBody("SERVICE_QUALITY", "还没服务就要投诉", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("投诉：已支付且服务中的订单可以立即提交异常工单")
    void create_inServicePaidOrder_shouldBeAcceptedWithSla() throws Exception {
        Long orderId = createOrder();
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"MOCK\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/orders/{id}/start", orderId)
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photos\":[\"/uploads/service-1.jpg\"]}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/orders/{id}/complaints", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(complaintBody("SERVICE_ATTITUDE", "服务中发生问题", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.responseDueAt").exists())
                .andExpect(jsonPath("$.data.firstRespondedAt").doesNotExist());
    }

    @Test
    @DisplayName("投诉：同一订单存在未结投诉时重复提交返回 80002")
    void create_duplicateOpenComplaint_shouldReturn80002() throws Exception {
        Long orderId = completedOrder();
        submitComplaint(orderId, data.tokenCustomer1());

        mockMvc.perform(post("/api/v1/orders/{id}/complaints", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(complaintBody("SERVICE_ATTITUDE", "再次投诉", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("投诉：非本人订单返回 403")
    void create_otherCustomerOrder_shouldReturn403() throws Exception {
        Long orderId = completedOrder();

        mockMvc.perform(post("/api/v1/orders/{id}/complaints", orderId)
                        .header(AUTH, bearer(data.tokenCustomer2()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(complaintBody("SERVICE_QUALITY", "越权投诉", null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(80005));
    }

    @Test
    @DisplayName("投诉：非平台上传的图片地址返回参数错误 10001")
    void create_invalidImage_shouldReturn10001() throws Exception {
        Long orderId = completedOrder();
        String body = """
                {"type":"OTHER","description":"图片地址不合法","images":["https://evil.example.com/a.png"]}
                """;

        mockMvc.perform(post("/api/v1/orders/{id}/complaints", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("我的投诉：客户仅看到本人提交的投诉")
    void listMine_shouldReturnOwnComplaints() throws Exception {
        Long orderId = completedOrder();
        submitComplaint(orderId, data.tokenCustomer1());

        mockMvc.perform(get("/api/v1/me/complaints")
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].orderId").value(orderId));

        mockMvc.perform(get("/api/v1/me/complaints")
                        .header(AUTH, bearer(data.tokenCustomer2())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    // ------------------------------------------------------------------
    // 客服处理投诉
    // ------------------------------------------------------------------

    @Test
    @DisplayName("投诉处理：红包补偿必须填写金额，缺失返回 10001")
    void handle_redPacketWithoutAmount_shouldReturn10001() throws Exception {
        Long orderId = completedOrder();
        Long complaintId = submitComplaint(orderId, data.tokenCustomer1());

        mockMvc.perform(post("/api/v1/admin/complaints/{id}/handling", complaintId)
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"RESOLVED","solution":"补偿 20 元红包","compensationType":"RED_PACKET"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("投诉处理：解决方案为空返回 10001")
    void handle_blankSolution_shouldReturn10001() throws Exception {
        Long orderId = completedOrder();
        Long complaintId = submitComplaint(orderId, data.tokenCustomer1());

        mockMvc.perform(post("/api/v1/admin/complaints/{id}/handling", complaintId)
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"PROCESSING","solution":"  ","compensationType":"NONE"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("投诉处理：记录解决方案与优惠券补偿，处理完毕不可重复处理")
    void handle_couponCompensation_shouldResolveOnce() throws Exception {
        Long orderId = completedOrder();
        Long complaintId = submitComplaint(orderId, data.tokenCustomer1());

        mockMvc.perform(get("/api/v1/admin/complaints")
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1));

        mockMvc.perform(post("/api/v1/admin/complaints/{id}/handling", complaintId)
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"RESOLVED","solution":"补发 30 元优惠券，下次可用",
                                 "compensationType":"COUPON","compensationAmountFen":3000}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.compensationType").value("COUPON"))
                .andExpect(jsonPath("$.data.compensationAmountFen").value(3000))
                .andExpect(jsonPath("$.data.solution").value("补发 30 元优惠券，下次可用"))
                .andExpect(jsonPath("$.data.handledAt").exists());
        assertThat(couponRepository.findByUserIdOrderByIssuedAtDesc(data.customer1().getId()))
                .singleElement()
                .satisfies(coupon -> {
                    assertThat(coupon.getComplaintId()).isEqualTo(complaintId);
                    assertThat(coupon.getAmountFen()).isEqualTo(3000L);
                    assertThat(coupon.getStatus()).isEqualTo("ISSUED");
                });

        mockMvc.perform(post("/api/v1/admin/complaints/{id}/handling", complaintId)
                        .header(AUTH, bearer(data.tokenAdmin()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"CLOSED","solution":"重复处理","compensationType":"NONE"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("投诉处理：未授予 complaint:handle 的管理员返回 403")
    void handle_withoutPermission_shouldReturn403() throws Exception {
        Long orderId = completedOrder();
        Long complaintId = submitComplaint(orderId, data.tokenCustomer1());
        String otherAdminToken = otherAdminToken();

        mockMvc.perform(post("/api/v1/admin/complaints/{id}/handling", complaintId)
                        .header(AUTH, bearer(otherAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"RESOLVED","solution":"无权限处理","compensationType":"NONE"}
                                """))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------
    // 辅助方法
    // ------------------------------------------------------------------

    private Long completedOrder() throws Exception {
        Long orderId = createOrder();
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"MOCK\"}"))
                .andExpect(status().isOk());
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
        return orderId;
    }

    private Long createOrder() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "itemId": %d,
                                  "quantity": 1,
                                  "staffId": %d,
                                  "contactName": "投诉测试客户",
                                  "contactPhone": "13800000000",
                                  "addressText": "上海市测试路 2 号",
                                  "serviceStartAt": "%s"
                                }
                                """.formatted(data.onSale().getId(), data.staff1().getId(),
                                mockDataInitializer.futureSlot().format(ISO))))
                .andExpect(status().isOk())
                .andReturn();
        Number id = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.data.id");
        return id.longValue();
    }

    private Long submitComplaint(Long orderId, String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/orders/{id}/complaints", orderId)
                        .header(AUTH, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(complaintBody("SERVICE_QUALITY", "服务未达到约定标准", "/uploads/c1.jpg")))
                .andExpect(status().isOk())
                .andReturn();
        Number id = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.data.id");
        return id.longValue();
    }

    private String complaintBody(String type, String description, String image) {
        String images = image == null ? "[]" : "[\"" + image + "\"]";
        return """
                {"type":"%s","description":"%s","images":%s}
                """.formatted(type, description, images);
    }

    private void grant(String code, String name, String type, SysUser admin) {
        SysPermission permission = permissionRepository.findByCode(code).orElseGet(() -> {
            SysPermission created = new SysPermission();
            created.setCode(code);
            created.setName(name);
            created.setModule(code.substring(0, code.indexOf(':')));
            created.setType(type);
            return permissionRepository.save(created);
        });
        SysUserPermission grant = new SysUserPermission();
        grant.setId(new SysUserPermissionId(admin.getId(), permission.getId()));
        grant.setGrantedBy(admin.getId());
        userPermissionRepository.save(grant);
    }

    /** 另一个没有投诉权限的管理员，用于校验权限点生效。 */
    private String otherAdminToken() {
        String suffix = String.format("%08d", Math.floorMod(System.nanoTime(), 100_000_000L));
        SysUser admin = new SysUser();
        admin.setPhone("136" + suffix);
        admin.setNickname("无权限管理员");
        admin.setPassword(passwordEncoder.encode("Test@1234"));
        admin.setRole(UserRole.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin.setSessionVersion(0L);
        SysUser saved = userRepository.save(admin);
        return jwtService.issue(saved.getId(), saved.getPhone(), saved.getRole()).token();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
