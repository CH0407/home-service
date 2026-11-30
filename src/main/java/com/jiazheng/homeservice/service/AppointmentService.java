package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.entity.Appointment;
import com.jiazheng.homeservice.repository.AppointmentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 预约记录业务层
 */
@Service
@Transactional
public class AppointmentService {

    /** 每页记录数 */
    public static final int PAGE_SIZE = 10;

    private final AppointmentRepository appointmentRepository;

    public AppointmentService(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    /** 多条件分页查询，空条件不参与过滤（按 ID 倒序） */
    public Page<Appointment> search(String keyword, String status, LocalDate serviceDate, int page) {
        Pageable pageable = pageable(page);
        Page<Appointment> result = appointmentRepository.search(
                normalize(keyword), normalize(status), serviceDate, pageable);
        if (result.getTotalPages() > 0 && page > result.getTotalPages()) {
            result = appointmentRepository.search(normalize(keyword), normalize(status), serviceDate,
                    PageRequest.of(result.getTotalPages() - 1, PAGE_SIZE, pageable.getSort()));
        }
        return result;
    }

    /** 最新预约（工作台展示） */
    public List<Appointment> findRecent() {
        return appointmentRepository.findFirst5ByOrderByIdDesc();
    }

    /** 按 ID 查询 */
    public Appointment findById(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("预约记录不存在或已被删除"));
    }

    /** 新增 / 修改（自动补齐创建时间） */
    public Appointment save(Appointment appointment) {
        if (appointment.getCreatedAt() == null) {
            appointment.setCreatedAt(LocalDateTime.now());
        }
        if (!StringUtils.hasText(appointment.getStatus())) {
            appointment.setStatus("待确认");
        }
        return appointmentRepository.save(appointment);
    }

    /** 删除 */
    public void delete(Long id) {
        appointmentRepository.deleteById(id);
    }

    /** 总数统计 */
    public long count() {
        return appointmentRepository.count();
    }

    /** 按状态统计 */
    public long countByStatus(String status) {
        return appointmentRepository.countByStatus(status);
    }

    private Pageable pageable(int page) {
        return PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"));
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
