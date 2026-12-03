package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.AppointmentRequest;
import com.homeservice.dto.response.AppointmentResponse;
import com.homeservice.entity.Appointment;
import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.AppointmentStatus;
import com.homeservice.entity.enums.ServiceItemStatus;
import com.homeservice.repository.AppointmentRepository;
import com.homeservice.repository.ServiceItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** 预约单：按当前用户归属做 CRUD。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final ServiceItemRepository itemRepository;

    public PageResult<AppointmentResponse> listMine(Long userId, AppointmentStatus status, LocalDate serviceDate,
                                                    String keyword, Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize);
        return PageResult.from(
                appointmentRepository.searchByUser(userId, status, serviceDate, blankToNull(keyword), pageable),
                AppointmentResponse::from);
    }

    public AppointmentResponse getMine(Long userId, Long id) {
        return AppointmentResponse.from(findOwned(userId, id));
    }

    @Transactional
    public AppointmentResponse create(Long userId, AppointmentRequest request) {
        ServiceItem item = requireOnSaleItem(request.itemId());
        Appointment appointment = new Appointment();
        appointment.setUserId(userId);
        appointment.setStatus(request.status() == null ? AppointmentStatus.PENDING_CONFIRM : request.status());
        apply(appointment, request, item);
        return AppointmentResponse.from(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentResponse update(Long userId, Long id, AppointmentRequest request) {
        Appointment appointment = findOwned(userId, id);
        ServiceItem item = requireOnSaleItem(request.itemId());
        if (request.status() != null) {
            appointment.setStatus(request.status());
        }
        apply(appointment, request, item);
        return AppointmentResponse.from(appointmentRepository.save(appointment));
    }

    @Transactional
    public void delete(Long userId, Long id) {
        appointmentRepository.delete(findOwned(userId, id));
    }

    private void apply(Appointment appointment, AppointmentRequest request, ServiceItem item) {
        appointment.setItemId(item.getId());
        appointment.setItemNameSnapshot(item.getName());
        appointment.setServiceDate(request.serviceDate());
        appointment.setTimeSlot(request.timeSlot().trim());
        appointment.setCustomerName(request.customerName().trim());
        appointment.setCustomerPhone(request.customerPhone().trim());
        appointment.setAddress(request.address().trim());
        appointment.setNote(request.note());
    }

    private Appointment findOwned(Long userId, Long id) {
        return appointmentRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(130001, "预约不存在", HttpStatus.NOT_FOUND));
    }

    private ServiceItem requireOnSaleItem(Long itemId) {
        ServiceItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new BizException(60003, "服务项目不存在", HttpStatus.NOT_FOUND));
        if (item.getStatus() != ServiceItemStatus.ON_SALE) {
            throw new BizException(80004, "服务项目已下架", HttpStatus.CONFLICT);
        }
        return item;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
