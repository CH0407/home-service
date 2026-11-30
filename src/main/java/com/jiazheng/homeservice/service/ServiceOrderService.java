package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.entity.ServiceOrder;
import com.jiazheng.homeservice.repository.ServiceOrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 用户订单业务层
 */
@Service
@Transactional
public class ServiceOrderService {

    /** 每页记录数 */
    public static final int PAGE_SIZE = 10;

    /** 允许的订单状态 */
    public static final List<String> ORDER_STATUSES = List.of("待服务", "服务中", "已完成", "已取消");

    private static final Set<String> ALLOWED_STATUSES = Set.copyOf(ORDER_STATUSES);

    private final ServiceOrderRepository orderRepository;

    public ServiceOrderService(ServiceOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /** 多条件分页查询：关键词、状态、服务时间区间 */
    public Page<ServiceOrder> search(String keyword, String status, LocalDate startDate, LocalDate endDate,
                                     int page) {
        Pageable pageable = pageable(page);
        LocalDateTime start = startDate == null ? null : startDate.atStartOfDay();
        LocalDateTime end = endDate == null ? null : endDate.atTime(23, 59, 59);
        Page<ServiceOrder> result = orderRepository.search(
                normalize(keyword), normalize(status), start, end, pageable);
        if (result.getTotalPages() > 0 && page > result.getTotalPages()) {
            result = orderRepository.search(normalize(keyword), normalize(status), start, end,
                    PageRequest.of(result.getTotalPages() - 1, PAGE_SIZE, pageable.getSort()));
        }
        return result;
    }

    /** 最新订单（工作台展示） */
    public List<ServiceOrder> findRecent() {
        return orderRepository.findFirst5ByOrderByIdDesc();
    }

    /** 按 ID 查询 */
    public ServiceOrder findById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("订单不存在或已被删除"));
    }

    /** 新增 / 修改（自动补齐订单编号、下单时间，并计算总金额） */
    public ServiceOrder save(ServiceOrder order) {
        if (!StringUtils.hasText(order.getOrderNo())) {
            order.setOrderNo(generateOrderNo());
        }
        if (order.getOrderTime() == null) {
            order.setOrderTime(LocalDateTime.now());
        }
        if (order.getQuantity() == null || order.getQuantity() < 1) {
            order.setQuantity(1);
        }
        if (!StringUtils.hasText(order.getStatus())) {
            order.setStatus("待服务");
        }
        if (order.getItem() != null) {
            order.setTotalAmount(order.getItem().getPrice()
                    .multiply(BigDecimal.valueOf(order.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP));
        }
        return orderRepository.save(order);
    }

    /** 快捷更新订单状态 */
    public void updateStatus(Long id, String status) {
        if (!ALLOWED_STATUSES.contains(status)) {
            throw new IllegalArgumentException("不支持的订单状态：" + status);
        }
        ServiceOrder order = findById(id);
        order.setStatus(status);
        orderRepository.save(order);
    }

    /** 删除 */
    public void delete(Long id) {
        orderRepository.deleteById(id);
    }

    /** 总数统计 */
    public long count() {
        return orderRepository.count();
    }

    /** 生成订单编号：HO + 时间戳 + 4 位随机数 */
    private String generateOrderNo() {
        return "HO" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"))
                + String.format("%04d", ThreadLocalRandom.current().nextInt(10000));
    }

    private Pageable pageable(int page) {
        return PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"));
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
