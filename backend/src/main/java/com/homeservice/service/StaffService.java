package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.StaffRequest;
import com.homeservice.dto.response.StaffResponse;
import com.homeservice.entity.Staff;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.SysUserRepository;
import com.homeservice.service.ItemStatusMachine.StaffAction;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/** 服务人员档案。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffService {

    private static final List<StaffStatus> PUBLIC_STATUSES =
            List.of(StaffStatus.IDLE, StaffStatus.BOOKED, StaffStatus.SERVED);

    private final StaffRepository staffRepository;
    private final SysUserRepository userRepository;
    private final ServiceOrderRepository orderRepository;
    private final ItemStatusMachine statusMachine;

    public PageResult<StaffResponse> listPublic(StaffStatus status, String serviceType, String keyword,
                                                Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "id"));
        Collection<StaffStatus> statuses;
        if (status == null) {
            statuses = PUBLIC_STATUSES;
        } else if (PUBLIC_STATUSES.contains(status)) {
            statuses = List.of(status);
        } else {
            return PageResult.from(Page.empty(pageable), StaffResponse::from);
        }
        Page<Staff> staff = staffRepository.searchPublic(statuses, blankToNull(serviceType),
                blankToNull(keyword), pageable);
        return PageResult.from(staff, StaffResponse::from);
    }

    public StaffResponse getPublic(Long id) {
        Staff staff = findStaff(id);
        if (!PUBLIC_STATUSES.contains(staff.getStatus()) || Boolean.TRUE.equals(staff.getBlockedFlag())) {
            throw new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND);
        }
        return StaffResponse.from(staff);
    }

    public PageResult<StaffResponse> listAdmin(StaffStatus status, String serviceType, String keyword,
                                               Integer page, Integer pageSize) {
        Pageable pageable = PageSupport.of(page, pageSize, Sort.by(Sort.Direction.DESC, "id"));
        Page<Staff> staff = staffRepository.searchAll(status, blankToNull(serviceType),
                blankToNull(keyword), pageable);
        return PageResult.from(staff, StaffResponse::from);
    }

    public StaffResponse getAny(Long id) {
        return StaffResponse.from(findStaff(id));
    }

    @Transactional
    public StaffResponse create(StaffRequest request) {
        userRepository.findById(request.userId())
                .orElseThrow(() -> new BizException(40400, "关联账号不存在", HttpStatus.NOT_FOUND));
        if (staffRepository.existsByUserId(request.userId())) {
            throw new BizException(70002, "该账号已有人员档案", HttpStatus.CONFLICT);
        }

        Staff staff = new Staff();
        staff.setUserId(request.userId());
        applyRequest(staff, request);
        staff.setStatus(request.status() == null ? StaffStatus.IDLE : request.status());
        staff.setHireDate(LocalDate.now());
        staff.setServedCount(0);
        staff.setBlockedFlag(Boolean.FALSE);
        return StaffResponse.from(staffRepository.save(staff));
    }

    @Transactional
    public StaffResponse update(Long id, StaffRequest request) {
        Staff staff = findStaff(id);
        userRepository.findById(request.userId())
                .orElseThrow(() -> new BizException(40400, "关联账号不存在", HttpStatus.NOT_FOUND));
        staffRepository.findByUserId(request.userId())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new BizException(70002, "该账号已有人员档案", HttpStatus.CONFLICT);
                });

        staff.setUserId(request.userId());
        applyRequest(staff, request);
        if (request.status() != null) {
            staff.setStatus(request.status());
        }
        return StaffResponse.from(staffRepository.save(staff));
    }

    @Transactional
    public void delete(Long id) {
        Staff staff = findStaff(id);
        if (orderRepository.existsByStaffId(id)) {
            throw new BizException(70004, "人员存在关联订单，不可删除", HttpStatus.CONFLICT);
        }
        staffRepository.delete(staff);
    }

    /** 结算回流：已成交且无在途订单的人员自动回到空闲（docs/03 §5.1）。 */
    @Transactional
    public int recycleServedStaff() {
        List<Staff> served = staffRepository.findByStatus(StaffStatus.SERVED);
        int recycled = 0;
        for (Staff staff : served) {
            if (orderRepository.existsByStaffIdAndStatus(staff.getId(), OrderStatus.CONFIRMED)) {
                continue;
            }
            staff.setStatus(statusMachine.link(staff.getStatus(), StaffAction.RECYCLE));
            staffRepository.save(staff);
            recycled++;
        }
        return recycled;
    }

    private void applyRequest(Staff staff, StaffRequest request) {
        staff.setName(request.name().trim());
        staff.setGender(request.gender());
        staff.setPhone(request.phone().trim());
        staff.setServiceType(request.serviceType().trim());
        staff.setYearsOfExperience(request.yearsOfExperience());
        staff.setIntro(request.intro());
    }

    private Staff findStaff(Long id) {
        return staffRepository.findById(id)
                .orElseThrow(() -> new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
