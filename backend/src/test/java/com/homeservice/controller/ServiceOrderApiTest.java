package com.homeservice.controller;

import com.homeservice.common.BizException;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.ServiceOrder;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.entity.enums.UserRole;
import com.homeservice.repository.OrderRefundRepository;
import com.homeservice.repository.ServiceItemRepository;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.security.AuthUser;
import com.homeservice.service.ServiceOrderService;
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

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 订单接口：创建、接单、拒绝、完成、取消、我的订单、详情与超时。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ServiceOrderApiTest {

    private static final String AUTH = "Authorization";
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ServiceOrderMockDataInitializer mockDataInitializer;

    @Autowired
    private ServiceOrderRepository orderRepository;

    @Autowired
    private StaffRepository staffRepository;

    @Autowired
    private ServiceItemRepository itemRepository;

    @Autowired
    private OrderRefundRepository refundRepository;

    @Autowired
    private ServiceOrderService orderService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private Fixtures data;

    @BeforeEach
    void setUp() {
        data = mockDataInitializer.initialize();
    }

    // ------------------------------------------------------------------
    // 创建订单
    // ------------------------------------------------------------------

    @Test
    @DisplayName("创建订单：客户下单进入待确认")
    void create_valid_shouldBePendingConfirm() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(data.onSale().getId(), data.staff1().getId(), futureSlot())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING_CONFIRM"))
                .andExpect(jsonPath("$.data.userId").value(data.customer1().getId()))
                .andExpect(jsonPath("$.data.staffId").value(data.staff1().getId()));
    }

    @Test
    @DisplayName("创建订单：下架项目不能下单，返回 80004")
    void create_offShelfItem_shouldReturn80004() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(data.offShelf().getId(), null, futureSlot())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80004));
    }

    @Test
    @DisplayName("创建订单：同一客户对同一项目重复下单返回 80002")
    void create_duplicateActiveOrder_shouldReturn80002() throws Exception {
        createOrder(data.tokenCustomer1(), data.onSale().getId(), data.staff1().getId(), futureSlot());

        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(data.onSale().getId(), data.staff1().getId(),
                                futureSlot().plusHours(1))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("创建订单：服务人员给自己的订单接单（自买自接）返回 403")
    void create_selfPurchase_shouldReturn403() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(data.onSale().getId(), data.staff1().getId(), futureSlot())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("创建订单：未登录返回 401")
    void create_anonymous_shouldReturn401() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(data.onSale().getId(), null, futureSlot())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    // ------------------------------------------------------------------
    // 接单 / 拒绝
    // ------------------------------------------------------------------

    @Test
    @DisplayName("确认接单：被指派服务人员接单后订单已确认、人员已预订")
    void confirm_assignedStaff_shouldConfirmAndBookStaff() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());

        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.CONFIRMED);
        assertThat(staffRepository.findById(data.staff1().getId()).orElseThrow().getStatus())
                .isEqualTo(StaffStatus.BOOKED);
    }

    @Test
    @DisplayName("确认接单：非被指派服务人员返回 403")
    void confirm_otherStaff_shouldReturn403() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());

        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff2())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("拒绝订单：理由为空返回参数错误 10001")
    void reject_blankReason_shouldReturn10001() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());

        mockMvc.perform(post("/api/v1/orders/{id}/rejection", orderId)
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("拒绝订单：被指派服务人员拒绝后进入已拒绝")
    void reject_assignedStaff_shouldReject() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());

        mockMvc.perform(post("/api/v1/orders/{id}/rejection", orderId)
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"时间冲突\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.cancelReason").value("时间冲突"));
    }

    // ------------------------------------------------------------------
    // 完成 / 取消
    // ------------------------------------------------------------------

    @Test
    @DisplayName("开始服务：未上传照片返回参数错误 10001")
    void start_withoutPhotos_shouldReturn10001() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        payMock(orderId);

        mockMvc.perform(post("/api/v1/orders/{id}/start", orderId)
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photos\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("开始服务：订单未支付时返回 80002，不能先服务后付款")
    void start_unpaid_shouldReturn80002() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/orders/{id}/start", orderId)
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photos\":[\"/uploads/service-1.jpg\"]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002))
                .andExpect(jsonPath("$.message").value("订单尚未支付，不能开始或完成服务"));
    }

    @Test
    @DisplayName("联系电话：接单并支付后向订单双方开放，完成后隐藏对方号码")
    void contactPhone_shouldOnlyBeVisibleDuringPaidActiveOrder() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contactPhone").doesNotExist());

        payMock(orderId);
        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.contactPhone").value("13800000000"));
        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.staffPhone").value(data.staff1().getPhone()));
    }

    @Test
    @DisplayName("开始服务：服务人员上传现场照片后进入服务中，且不可再取消")
    void start_withPhotos_shouldEnterInService() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        payMock(orderId);

        mockMvc.perform(post("/api/v1/orders/{id}/start", orderId)
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photos\":[\"/uploads/service-1.jpg\",\"/uploads/service-2.jpg\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_SERVICE"))
                .andExpect(jsonPath("$.data.startedAt").exists())
                .andExpect(jsonPath("$.data.servicePhotos.length()").value(2));

        mockMvc.perform(get("/api/v1/orders/{id}/cancellation-quote", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancellable").value(false))
                .andExpect(jsonPath("$.data.rule").value("服务已开始，不可取消，如有问题请提交投诉"));
    }

    @Test
    @DisplayName("开始服务：客户本人不能开始服务，返回 403")
    void start_byCustomer_shouldReturn403() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/orders/{id}/start", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photos\":[\"/uploads/service-1.jpg\"]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("确认完成：已确认订单未开始服务不能直接完成，返回 80002")
    void complete_withoutStart_shouldReturn80002() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        payMock(orderId);

        mockMvc.perform(post("/api/v1/orders/{id}/completion", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("确认完成：开始服务后客户确认完成，订单已完成、人员已成交")
    void complete_customer_shouldComplete() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        payMock(orderId);
        mockMvc.perform(post("/api/v1/orders/{id}/start", orderId)
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photos\":[\"/uploads/service-1.jpg\"]}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/orders/{id}/completion", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETION_PENDING"));
        mockMvc.perform(post("/api/v1/orders/{id}/completion", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        assertThat(staffRepository.findById(data.staff1().getId()).orElseThrow().getStatus())
                .isEqualTo(StaffStatus.SERVED);
    }

    @Test
    @DisplayName("自动确认：提交完成 24 小时且无未结投诉时自动完成")
    void autoConfirmCompletion_shouldCompleteAfter24Hours() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        payMock(orderId);
        mockMvc.perform(post("/api/v1/orders/{id}/start", orderId)
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photos\":[\"/uploads/service-1.jpg\"]}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/orders/{id}/completion", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        entityManager.flush();
        jdbcTemplate.update("update service_order set completion_submitted_at = ? where id = ?",
                LocalDateTime.now().minusHours(25), orderId);
        entityManager.clear();

        int confirmed = orderService.autoConfirmCompletionPendingOrders();

        assertThat(confirmed).isGreaterThanOrEqualTo(1);
        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.COMPLETED);
    }

    @Test
    @DisplayName("取消订单：客户取消待确认订单成功")
    void cancel_customer_shouldCancel() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());

        mockMvc.perform(post("/api/v1/orders/{id}/cancellations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"临时有事\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("取消订单：其他客户取消返回 403")
    void cancel_otherCustomer_shouldReturn403() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());

        mockMvc.perform(post("/api/v1/orders/{id}/cancellations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer2()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"越权\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("终态保护：已取消订单不能再次确认，返回 80002")
    void confirm_cancelledOrder_shouldReturn80002() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/cancellations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"先取消\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    // ------------------------------------------------------------------
    // 我的订单 / 详情
    // ------------------------------------------------------------------

    @Test
    @DisplayName("我的订单：客户视角仅返回本人订单")
    void listMine_customerSide_shouldOnlyReturnOwn() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());

        mockMvc.perform(get("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .param("side", "customer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(orderId));

        mockMvc.perform(get("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer2()))
                        .param("side", "customer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    @DisplayName("我的订单：服务人员视角仅返回指派给本人的订单")
    void listMine_staffSide_shouldOnlyReturnAssigned() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());

        mockMvc.perform(get("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenStaff1()))
                        .param("side", "staff"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(orderId));

        mockMvc.perform(get("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenStaff2()))
                        .param("side", "staff"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    @DisplayName("我的订单：普通用户使用服务人员视角返回 403")
    void listMine_userAsStaff_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .param("side", "staff"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(1003));
    }

    @Test
    @DisplayName("我的订单：非法视角参数返回参数错误 10001")
    void listMine_invalidSide_shouldReturn10001() throws Exception {
        mockMvc.perform(get("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .param("side", "admin"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(10001));
    }

    @Test
    @DisplayName("订单详情：买卖双方与管理员可看")
    void detail_partiesAndAdmin_shouldAllow() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(orderId));

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header(AUTH, bearer(data.tokenAdmin())))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("订单详情：非买卖双方返回 80005")
    void detail_otherCustomer_shouldReturn80005() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());

        mockMvc.perform(get("/api/v1/orders/{id}", orderId)
                        .header(AUTH, bearer(data.tokenCustomer2())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(80005));
    }

    // ------------------------------------------------------------------
    // EX-02：同时段订单自动取消
    // ------------------------------------------------------------------

    @Test
    @DisplayName("按时段选人：同一人员同一时段第二次下单直接返回 80002")
    void create_sameStaffSameSlot_shouldReturn80002() throws Exception {
        LocalDateTime slot = futureSlot();
        createOrder(data.tokenCustomer1(), data.onSale().getId(), data.staff1().getId(), slot);

        mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(data.tokenCustomer2()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(data.onSale().getId(), data.staff1().getId(), slot)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("同项目同时段不同人员订单互不占用，均可确认接单")
    void confirm_sameItemSlotDifferentStaff_shouldNotCancelOther() throws Exception {
        LocalDateTime slot = futureSlot();
        Long first = createOrder(data.tokenCustomer1(), data.onSale().getId(), data.staff1().getId(), slot);
        Long second = createOrder(data.tokenCustomer2(), data.onSale().getId(), data.staff2().getId(), slot);

        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", first)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        ServiceOrder other = orderRepository.findById(second).orElseThrow();
        assertThat(other.getStatus()).isEqualTo(OrderStatus.PENDING_CONFIRM);

        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", second)
                        .header(AUTH, bearer(data.tokenStaff2())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }

    // ------------------------------------------------------------------
    // 改约
    // ------------------------------------------------------------------

    @Test
    @DisplayName("改约：新时间与该客户其他进行中订单重叠返回 80002")
    void reschedule_overlappingOtherActiveOrder_shouldReturn80002() throws Exception {
        Long secondItemId = createOnSaleItem("改约冲突项目");
        Long first = createOrder(data.tokenCustomer1(), data.onSale().getId(), null, futureSlot());
        Long second = createOrder(data.tokenCustomer1(), secondItemId, null, futureSlot().plusHours(3));

        LocalDateTime overlapping = orderRepository.findById(second).orElseThrow().getServiceStartAt();
        mockMvc.perform(patch("/api/v1/orders/{id}/service-time", first)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"%s\"}".formatted(overlapping.format(ISO))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("改约：换成不冲突的时段可成功")
    void reschedule_toFreeSlot_shouldSucceed() throws Exception {
        Long first = createOrder(data.tokenCustomer1(), data.onSale().getId(), null, futureSlot());
        LocalDateTime newStart = futureSlot().plusDays(1).withHour(14).withMinute(0);

        mockMvc.perform(patch("/api/v1/orders/{id}/service-time", first)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serviceStartAt\":\"%s\"}".formatted(newStart.format(ISO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    // ------------------------------------------------------------------
    // EX-01：确认超时
    // ------------------------------------------------------------------

    @Test
    @DisplayName("EX-01：超过 48 小时未确认的订单被定时任务取消")
    void cancelTimedOutOrders_shouldCancelExpired() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        jdbcTemplate.update("update service_order set created_at = ? where id = ?",
                LocalDateTime.now().minusHours(49), orderId);
        entityManager.flush();
        entityManager.clear();

        int cancelled = orderService.cancelTimedOutOrders();

        assertThat(cancelled).isGreaterThanOrEqualTo(1);
        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus())
                .isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    @DisplayName("支付超时：接单后 30 分钟未支付自动取消并释放人员")
    void cancelExpiredUnpaidOrders_shouldCancelUnpaid() throws Exception {
        Long unpaid = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", unpaid)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        jdbcTemplate.update("update service_order set accepted_at = ? where id = ?",
                LocalDateTime.now().minusMinutes(31), unpaid);
        entityManager.flush();
        entityManager.clear();

        int cancelled = orderService.cancelExpiredUnpaidOrders();

        assertThat(cancelled).isGreaterThanOrEqualTo(1);
        ServiceOrder order = orderRepository.findById(unpaid).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getCancelReason()).contains("未支付");
    }

    @Test
    @DisplayName("接单邀请：服务人员超过 30 分钟未确认时邀请失效")
    void expireWorkerOffers_shouldExpirePendingInvitation() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        jdbcTemplate.update("update service_order set offer_expires_at = ? where id = ?",
                LocalDateTime.now().minusMinutes(1), orderId);
        entityManager.flush();
        entityManager.clear();

        int expired = orderService.expireWorkerOffers();

        assertThat(expired).isGreaterThanOrEqualTo(1);
        ServiceOrder order = orderRepository.findById(orderId).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.REJECTED);
        assertThat(order.getCancelReason()).contains("邀请已失效");
    }

    @Test
    @DisplayName("确认接单：人员已有已确认订单时，另一时段订单仍可确认")
    void confirm_secondOrderInAnotherSlot_shouldSucceed() throws Exception {
        LocalDateTime firstSlot = futureSlot();
        LocalDateTime secondSlot = firstSlot.plusHours(3);
        Long first = createOrder(data.tokenCustomer1(), data.onSale().getId(), data.staff1().getId(), firstSlot);
        Long second = createOrder(data.tokenCustomer2(), data.onSale().getId(), data.staff1().getId(), secondSlot);

        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", first)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", second)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        assertThat(staffRepository.findById(data.staff1().getId()).orElseThrow().getStatus())
                .isEqualTo(StaffStatus.BOOKED);
    }

    @Test
    @DisplayName("确认接单：接单邀请已过期时不能确认，返回 80002")
    void confirm_expiredOffer_shouldReturn80002() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        jdbcTemplate.update("update service_order set offer_expires_at = ? where id = ?",
                LocalDateTime.now().minusMinutes(1), orderId);
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(80002));
    }

    @Test
    @DisplayName("已支付订单改派后被拒绝：自动全额退款，不产生资金卡死")
    void reassignThenReject_paidOrder_shouldAutoRefund() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", orderId)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        payMock(orderId);

        orderService.reassign(adminUser(), orderId, data.staff2().getId());
        mockMvc.perform(post("/api/v1/orders/{id}/rejection", orderId)
                        .header(AUTH, bearer(data.tokenStaff2()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"临时无法上门\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"));
        entityManager.flush();
        entityManager.clear();

        ServiceOrder order = orderRepository.findById(orderId).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.REJECTED);
        assertThat(order.getRefundedFen()).isEqualTo(10000L);
        var refunds = refundRepository.findByOrderIdOrderByCreatedAtDesc(orderId);
        assertThat(refunds).hasSize(1);
        assertThat(refunds.get(0).getAmountFen()).isEqualTo(10000L);
        assertThat(refunds.get(0).getStatus().name()).isEqualTo("SUCCESS");
    }

    @Test
    @DisplayName("待确认订单已过预约开始时间仍可免费取消")
    void cancel_pendingOrderPastStart_shouldSucceed() throws Exception {
        Long orderId = createOrder(data.tokenCustomer1(), data.onSale().getId(),
                data.staff1().getId(), futureSlot());
        jdbcTemplate.update("update service_order set service_start_at = ? where id = ?",
                LocalDateTime.now().minusMinutes(10), orderId);
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post("/api/v1/orders/{id}/cancellations", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"临时取消\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cancelFeeFen").value(0));
    }

    @Test
    @DisplayName("改派：新人员完整时段与该人员已确认订单重叠时返回 80002")
    void reassign_overlappingStaffInterval_shouldReturn80002() throws Exception {
        LocalDateTime slot = futureSlot();
        Long first = createOrder(data.tokenCustomer1(), data.onSale().getId(), data.staff1().getId(), slot);
        mockMvc.perform(post("/api/v1/orders/{id}/confirmation", first)
                        .header(AUTH, bearer(data.tokenStaff1())))
                .andExpect(status().isOk());
        Long second = createOrder(data.tokenCustomer2(), data.onSale().getId(), data.staff2().getId(),
                slot.plusMinutes(30));

        assertThatThrownBy(() -> orderService.reassign(adminUser(), second, data.staff1().getId()))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getCode())
                .isEqualTo(80002);
    }

    private AuthUser adminUser() {
        return new AuthUser(data.admin().getId(), data.admin().getPhone(), UserRole.ADMIN, "jti", Instant.now());
    }

    private Long createOnSaleItem(String name) {
        ServiceItem item = new ServiceItem();
        item.setCategoryId(data.category().getId());
        item.setName(name + "-" + System.nanoTime());
        item.setSummary("改约测试项目");
        item.setPriceFen(10000);
        item.setUnit("次");
        item.setDurationMinutes(60);
        item.setStatus(ServiceItemStatus.ON_SALE);
        item.setSalesCount(0);
        return itemRepository.save(item).getId();
    }

    private void payMock(Long orderId) throws Exception {
        mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                        .header(AUTH, bearer(data.tokenCustomer1()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"channel\":\"MOCK\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));
    }

    private LocalDateTime futureSlot() {
        return mockDataInitializer.futureSlot();
    }

    private Long createOrder(String token, Long itemId, Long staffId, LocalDateTime startAt) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .header(AUTH, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderBody(itemId, staffId, startAt)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        Number id = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.data.id");
        return id.longValue();
    }

    private String orderBody(Long itemId, Long staffId, LocalDateTime startAt) {
        return """
                {
                  "itemId": %d,
                  "quantity": 1,
                  "staffId": %s,
                  "contactName": "测试客户",
                  "contactPhone": "13800000000",
                  "addressText": "上海市测试路 1 号",
                  "serviceStartAt": "%s",
                  "remark": "接口测试"
                }
                """.formatted(itemId, staffId == null ? "null" : staffId, startAt.format(ISO));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
