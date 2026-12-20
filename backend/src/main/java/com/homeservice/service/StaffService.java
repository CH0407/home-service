package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.common.PageResult;
import com.homeservice.common.PageSupport;
import com.homeservice.dto.request.StaffRequest;
import com.homeservice.dto.response.StaffResponse;
import com.homeservice.entity.Staff;
import com.homeservice.entity.StaffScore;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.entity.enums.StaffStatus;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.StaffRepository;
import com.homeservice.repository.StaffScoreRepository;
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
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 服务人员档案。 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StaffService {

    private static final List<StaffStatus> PUBLIC_STATUSES =
            List.of(StaffStatus.IDLE, StaffStatus.BOOKED, StaffStatus.SERVED);
    /** 已占用服务人员完整时段的订单状态。 */
    private static final Set<OrderStatus> OCCUPIED_STATUSES =
            Set.of(OrderStatus.CONFIRMED, OrderStatus.IN_SERVICE, OrderStatus.COMPLETION_PENDING);
    private static final String SORT_RANK = "rank";
    private static final String SORT_DEFAULT = "default";

    private final StaffRepository staffRepository;
    private final StaffScoreRepository staffScoreRepository;
    private final SysUserRepository userRepository;
    private final ServiceOrderRepository orderRepository;
    private final ItemStatusMachine statusMachine;

    /**
     * 公开人员列表：默认按排名分降序（rank），支持 sort=default 回退为 id 倒序。
     * 冻结或无得分的人员排在已排名人员之后；仅返回等级，不返回原始分数。
     */
    public PageResult<StaffResponse> listPublic(StaffStatus status, String serviceType, String keyword,
                                                String sort, Integer page, Integer pageSize) {
        String normalizedSort = normalizeSort(sort);
        Pageable pageable = PageSupport.of(page, pageSize, Sort.unsorted());
        Collection<StaffStatus> statuses;
        if (status == null) {
            statuses = PUBLIC_STATUSES;
        } else if (PUBLIC_STATUSES.contains(status)) {
            statuses = List.of(status);
        } else {
            return new PageResult<>(List.of(), 0, pageable.getPageNumber() + 1, pageable.getPageSize());
        }
        List<Staff> staffList = new ArrayList<>(staffRepository.searchPublicList(statuses,
                blankToNull(serviceType), blankToNull(keyword)));
        Map<Long, StaffScore> scores = loadScores(staffList);
        if (SORT_DEFAULT.equals(normalizedSort)) {
            staffList.sort(Comparator.comparing(Staff::getId).reversed());
        } else {
            staffList.sort(Comparator
                    .comparingDouble((Staff staff) -> rankScore(staff, scores)).reversed()
                    .thenComparing(Staff::getId, Comparator.reverseOrder()));
        }
        int from = Math.min(pageable.getPageNumber() * pageable.getPageSize(), staffList.size());
        int to = Math.min(from + pageable.getPageSize(), staffList.size());
        List<StaffResponse> records = staffList.subList(from, to).stream()
                .map(staff -> StaffResponse.fromPublic(staff, scores.get(staff.getUserId())))
                .toList();
        return new PageResult<>(records, staffList.size(), pageable.getPageNumber() + 1, pageable.getPageSize());
    }

    public StaffResponse getPublic(Long id) {
        Staff staff = findStaff(id);
        if (!PUBLIC_STATUSES.contains(staff.getStatus()) || Boolean.TRUE.equals(staff.getBlockedFlag())) {
            throw new BizException(70001, "服务人员不存在", HttpStatus.NOT_FOUND);
        }
        StaffScore score = staffScoreRepository.findByUserId(staff.getUserId()).orElse(null);
        return StaffResponse.fromPublic(staff, score);
    }

    private String normalizeSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return SORT_RANK;
        }
        String normalized = sort.trim().toLowerCase();
        if (SORT_RANK.equals(normalized) || SORT_DEFAULT.equals(normalized)) {
            return normalized;
        }
        throw new BizException(10001, "sort 仅支持 rank、default");
    }

    /** 冻结或无得分人员视作未排名，排序值为 -1，排在所有正常得分之后。 */
    private double rankScore(Staff staff, Map<Long, StaffScore> scores) {
        StaffScore score = scores.get(staff.getUserId());
        if (score == null || Boolean.TRUE.equals(score.getFrozen()) || score.getScore() == null) {
            return -1;
        }
        return score.getScore().doubleValue();
    }

    private Map<Long, StaffScore> loadScores(List<Staff> staffList) {
        if (staffList.isEmpty()) {
            return Map.of();
        }
        List<Long> userIds = staffList.stream().map(Staff::getUserId).distinct().toList();
        Map<Long, StaffScore> scores = new HashMap<>();
        for (StaffScore score : staffScoreRepository.findByUserIdIn(userIds)) {
            scores.put(score.getUserId(), score);
        }
        return scores;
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

        StaffStatus initialStatus = request.status() == null ? StaffStatus.IDLE : request.status();
        if (initialStatus == StaffStatus.BOOKED || initialStatus == StaffStatus.SERVED) {
            throw new BizException(2001, "BOOKED/SERVED 状态由订单履约自动维护，不能手工创建", HttpStatus.CONFLICT);
        }
        Staff staff = new Staff();
        staff.setUserId(request.userId());
        applyRequest(staff, request);
        staff.setStatus(initialStatus);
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
        if (request.status() != null && request.status() != staff.getStatus()) {
            if (request.status() == StaffStatus.BOOKED || request.status() == StaffStatus.SERVED) {
                throw new BizException(2001, "BOOKED/SERVED 状态由订单履约自动维护，不能手工修改", HttpStatus.CONFLICT);
            }
            if (orderRepository.existsByStaffIdAndStatusIn(staff.getId(), OCCUPIED_STATUSES)) {
                throw new BizException(2001, "该服务人员存在服务中或已确认的在途订单，不可修改状态", HttpStatus.CONFLICT);
            }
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
            if (orderRepository.existsByStaffIdAndStatusIn(staff.getId(), OCCUPIED_STATUSES)) {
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
