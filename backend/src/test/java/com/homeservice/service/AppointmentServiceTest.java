package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.dto.request.AppointmentRequest;
import com.homeservice.dto.response.AppointmentResponse;
import com.homeservice.entity.Appointment;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.AppointmentStatus;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.repository.AppointmentRepository;
import com.homeservice.repository.ServiceItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 预约服务单元测试：不启动 Spring 容器，用 Mockito 替身验证业务规则。 */
@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    private static final Long USER_ID = 7L;
    private static final Long APPOINTMENT_ID = 11L;
    private static final Long ITEM_ID = 3L;
    private static final LocalDate SERVICE_DATE = LocalDate.now().plusDays(5);
    private static final String TIME_SLOT = "上午（08:00-12:00）";

    @Mock
    private AppointmentRepository appointmentRepository;

    @Mock
    private ServiceItemRepository itemRepository;

    @Mock
    private ServiceOrderService orderService;

    @Mock
    private PlatformConfigService configService;

    @InjectMocks
    private AppointmentService appointmentService;

    @BeforeEach
    void setUp() {
        lenient().when(configService.advanceDays()).thenReturn(14);
    }

    @Test
    @DisplayName("列表：按当前用户过滤，空白关键词转为 null")
    void listMine_shouldFilterByUserAndNormalizeKeyword() {
        Appointment appointment = appointment(APPOINTMENT_ID, USER_ID, AppointmentStatus.CONFIRMED);
        Page<Appointment> page = new PageImpl<>(List.of(appointment), PageRequest.of(0, 20), 1);
        when(appointmentRepository.searchByUser(
                eq(USER_ID), eq(AppointmentStatus.CONFIRMED), eq(SERVICE_DATE), isNull(), any(Pageable.class)))
                .thenReturn(page);

        PageResult<AppointmentResponse> result = appointmentService.listMine(
                USER_ID, AppointmentStatus.CONFIRMED, SERVICE_DATE, "   ", 1, 20);

        assertThat(result.total()).isEqualTo(1);
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.pageSize()).isEqualTo(20);
        assertThat(result.records()).singleElement()
                .satisfies(response -> {
                    assertThat(response.id()).isEqualTo(APPOINTMENT_ID);
                    assertThat(response.itemName()).isEqualTo("标准保洁");
                    assertThat(response.status()).isEqualTo(AppointmentStatus.CONFIRMED);
                });

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(appointmentRepository).searchByUser(
                eq(USER_ID), eq(AppointmentStatus.CONFIRMED), eq(SERVICE_DATE), isNull(), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
    }

    @Test
    @DisplayName("详情：预约不属于当前用户时返回 130001")
    void getMine_shouldThrowWhenNotOwned() {
        when(appointmentRepository.findByIdAndUserId(APPOINTMENT_ID, USER_ID)).thenReturn(Optional.empty());

        BizException ex = bizException(() -> appointmentService.getMine(USER_ID, APPOINTMENT_ID));

        assertThat(ex.getCode()).isEqualTo(130001);
        assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(ex.getMessage()).isEqualTo("预约不存在");
    }

    @Test
    @DisplayName("创建：写入项目快照，未传状态时默认待确认")
    void create_shouldSnapshotItemAndDefaultStatus() {
        ServiceItem item = onSaleItem();
        when(itemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));
        when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AppointmentRequest request = request(ITEM_ID, "  " + TIME_SLOT + "  ");

        AppointmentResponse response = appointmentService.create(USER_ID, request);

        assertThat(response.id()).isNull();
        assertThat(response.itemId()).isEqualTo(ITEM_ID);
        assertThat(response.itemName()).isEqualTo("标准保洁");
        assertThat(response.status()).isEqualTo(AppointmentStatus.PENDING_CONFIRM);
        assertThat(response.serviceDate()).isEqualTo(SERVICE_DATE);
        assertThat(response.timeSlot()).isEqualTo(TIME_SLOT);
        assertThat(response.customerName()).isEqualTo("张三");
        assertThat(response.customerPhone()).isEqualTo("13800138000");
        assertThat(response.address()).isEqualTo("测试地址");

        ArgumentCaptor<Appointment> saved = ArgumentCaptor.forClass(Appointment.class);
        verify(appointmentRepository).save(saved.capture());
        assertThat(saved.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(saved.getValue().getItemNameSnapshot()).isEqualTo("标准保洁");
        assertThat(saved.getValue().getStatus()).isEqualTo(AppointmentStatus.PENDING_CONFIRM);
    }

    @Test
    @DisplayName("创建：项目不存在时返回 60003")
    void create_shouldThrowWhenItemMissing() {
        when(itemRepository.findById(ITEM_ID)).thenReturn(Optional.empty());

        BizException ex = bizException(() -> appointmentService.create(USER_ID, request(ITEM_ID, TIME_SLOT)));

        assertThat(ex.getCode()).isEqualTo(60003);
        assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    @DisplayName("创建：项目已下架时返回 80004")
    void create_shouldThrowWhenItemOffShelf() {
        ServiceItem item = onSaleItem();
        item.setStatus(ServiceItemStatus.OFF_SHELF);
        when(itemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));

        BizException ex = bizException(() -> appointmentService.create(USER_ID, request(ITEM_ID, TIME_SLOT)));

        assertThat(ex.getCode()).isEqualTo(80004);
        assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    @DisplayName("创建：预约日期早于今天返回 10001")
    void create_shouldRejectPastDate() {
        when(itemRepository.findById(ITEM_ID)).thenReturn(Optional.of(onSaleItem()));
        AppointmentRequest request = new AppointmentRequest(
                ITEM_ID, LocalDate.now().minusDays(1), TIME_SLOT,
                "张三", "13800138000", "测试地址", "备注");

        BizException ex = bizException(() -> appointmentService.create(USER_ID, request));

        assertThat(ex.getCode()).isEqualTo(10001);
        assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    @DisplayName("创建：预约日期超过未来 14 天返回 10001")
    void create_shouldRejectDateBeyondAdvanceWindow() {
        when(itemRepository.findById(ITEM_ID)).thenReturn(Optional.of(onSaleItem()));
        AppointmentRequest request = new AppointmentRequest(
                ITEM_ID, LocalDate.now().plusDays(15), TIME_SLOT,
                "张三", "13800138000", "测试地址", "备注");

        BizException ex = bizException(() -> appointmentService.create(USER_ID, request));

        assertThat(ex.getCode()).isEqualTo(10001);
        assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    @DisplayName("创建：未来第 14 天为边界允许值")
    void create_shouldAllowLastAdvanceDay() {
        when(itemRepository.findById(ITEM_ID)).thenReturn(Optional.of(onSaleItem()));
        when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        LocalDate lastDay = LocalDate.now().plusDays(14);
        AppointmentRequest request = new AppointmentRequest(
                ITEM_ID, lastDay, TIME_SLOT,
                "张三", "13800138000", "测试地址", "备注");

        AppointmentResponse response = appointmentService.create(USER_ID, request);

        assertThat(response.serviceDate()).isEqualTo(lastDay);
    }

    @Test
    @DisplayName("修改：更新字段与项目快照，状态保持服务端原值")
    void update_shouldApplyChanges() {
        Appointment existing = appointment(APPOINTMENT_ID, USER_ID, AppointmentStatus.PENDING_CONFIRM);
        ServiceItem item = onSaleItem();
        item.setName("深度保洁");
        when(appointmentRepository.findByIdAndUserId(APPOINTMENT_ID, USER_ID)).thenReturn(Optional.of(existing));
        when(itemRepository.findById(ITEM_ID)).thenReturn(Optional.of(item));
        when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        LocalDate newDate = SERVICE_DATE.plusDays(1);
        AppointmentRequest request = new AppointmentRequest(
                ITEM_ID, newDate, "下午（12:00-18:00）",
                " 李四 ", "13900139000", " 新地址 ", "已改期");

        AppointmentResponse response = appointmentService.update(USER_ID, APPOINTMENT_ID, request);

        assertThat(response.id()).isEqualTo(APPOINTMENT_ID);
        assertThat(response.itemName()).isEqualTo("深度保洁");
        assertThat(response.status()).isEqualTo(AppointmentStatus.PENDING_CONFIRM);
        assertThat(response.serviceDate()).isEqualTo(newDate);
        assertThat(response.timeSlot()).isEqualTo("下午（12:00-18:00）");
        assertThat(response.customerName()).isEqualTo("李四");
        assertThat(response.customerPhone()).isEqualTo("13900139000");
        assertThat(response.address()).isEqualTo("新地址");
    }

    @Test
    @DisplayName("修改：已确认的预约不会被客户端改回待确认")
    void update_shouldNotOverrideServerControlledStatus() {
        Appointment existing = appointment(APPOINTMENT_ID, USER_ID, AppointmentStatus.CONFIRMED);
        when(appointmentRepository.findByIdAndUserId(APPOINTMENT_ID, USER_ID)).thenReturn(Optional.of(existing));
        when(itemRepository.findById(ITEM_ID)).thenReturn(Optional.of(onSaleItem()));
        when(appointmentRepository.save(any(Appointment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AppointmentResponse response = appointmentService.update(USER_ID, APPOINTMENT_ID,
                request(ITEM_ID, TIME_SLOT));

        assertThat(response.status()).isEqualTo(AppointmentStatus.CONFIRMED);
    }

    @Test
    @DisplayName("修改：过去日期与超 14 天日期均返回 10001")
    void update_shouldRejectInvalidServiceDate() {
        Appointment existing = appointment(APPOINTMENT_ID, USER_ID, AppointmentStatus.PENDING_CONFIRM);
        when(appointmentRepository.findByIdAndUserId(APPOINTMENT_ID, USER_ID)).thenReturn(Optional.of(existing));
        when(itemRepository.findById(ITEM_ID)).thenReturn(Optional.of(onSaleItem()));
        AppointmentRequest past = new AppointmentRequest(
                ITEM_ID, LocalDate.now().minusDays(1), TIME_SLOT,
                "李四", "13900139000", "新地址", "已改期");
        AppointmentRequest far = new AppointmentRequest(
                ITEM_ID, LocalDate.now().plusDays(20), TIME_SLOT,
                "李四", "13900139000", "新地址", "已改期");

        assertThat(bizException(() -> appointmentService.update(USER_ID, APPOINTMENT_ID, past)).getCode())
                .isEqualTo(10001);
        assertThat(bizException(() -> appointmentService.update(USER_ID, APPOINTMENT_ID, far)).getCode())
                .isEqualTo(10001);
        verify(appointmentRepository, never()).save(any(Appointment.class));
    }

    @Test
    @DisplayName("修改：预约不属于当前用户时返回 130001")
    void update_shouldThrowWhenNotOwned() {
        when(appointmentRepository.findByIdAndUserId(APPOINTMENT_ID, USER_ID)).thenReturn(Optional.empty());

        BizException ex = bizException(() ->
                appointmentService.update(USER_ID, APPOINTMENT_ID, request(ITEM_ID, TIME_SLOT)));

        assertThat(ex.getCode()).isEqualTo(130001);
        assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(itemRepository, never()).findById(any());
    }

    @Test
    @DisplayName("删除：仅删除当前用户的预约")
    void delete_shouldDeleteOwnedAppointment() {
        Appointment existing = appointment(APPOINTMENT_ID, USER_ID, AppointmentStatus.PENDING_CONFIRM);
        when(appointmentRepository.findByIdAndUserId(APPOINTMENT_ID, USER_ID)).thenReturn(Optional.of(existing));

        appointmentService.delete(USER_ID, APPOINTMENT_ID);

        verify(appointmentRepository).delete(existing);
    }

    @Test
    @DisplayName("删除：预约不属于当前用户时返回 130001 且不执行删除")
    void delete_shouldThrowWhenNotOwned() {
        when(appointmentRepository.findByIdAndUserId(APPOINTMENT_ID, USER_ID)).thenReturn(Optional.empty());

        BizException ex = bizException(() -> appointmentService.delete(USER_ID, APPOINTMENT_ID));

        assertThat(ex.getCode()).isEqualTo(130001);
        assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(appointmentRepository, never()).delete(any(Appointment.class));
    }

    // ------------------------------------------------------------------
    // 测试数据构造
    // ------------------------------------------------------------------

    private Appointment appointment(Long id, Long userId, AppointmentStatus status) {
        Appointment appointment = new Appointment();
        appointment.setId(id);
        appointment.setUserId(userId);
        appointment.setItemId(ITEM_ID);
        appointment.setItemNameSnapshot("标准保洁");
        appointment.setServiceDate(SERVICE_DATE);
        appointment.setTimeSlot(TIME_SLOT);
        appointment.setStatus(status);
        appointment.setCustomerName("张三");
        appointment.setCustomerPhone("13800138000");
        appointment.setAddress("测试地址");
        return appointment;
    }

    private ServiceItem onSaleItem() {
        ServiceItem item = new ServiceItem();
        item.setId(ITEM_ID);
        item.setName("标准保洁");
        item.setStatus(ServiceItemStatus.ON_SALE);
        return item;
    }

    private AppointmentRequest request(Long itemId, String timeSlot) {
        return new AppointmentRequest(
                itemId, SERVICE_DATE, timeSlot,
                " 张三 ", "13800138000", " 测试地址 ", "备注");
    }

    private BizException bizException(Runnable action) {
        Throwable thrown = catchThrowable(action::run);
        assertThat(thrown).isInstanceOf(BizException.class);
        return (BizException) thrown;
    }
}
