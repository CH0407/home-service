package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.entity.Staff;
import com.jiazheng.homeservice.repository.StaffRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 服务人员业务层
 */
@Service
@Transactional
public class StaffService {

    /** 每页记录数 */
    public static final int PAGE_SIZE = 10;

    private final StaffRepository staffRepository;

    public StaffService(StaffRepository staffRepository) {
        this.staffRepository = staffRepository;
    }

    /** 多条件分页查询，空条件不参与过滤（按 ID 倒序） */
    public Page<Staff> search(String keyword, String serviceType, String status, int page) {
        Pageable pageable = pageable(page);
        Page<Staff> result = staffRepository.search(
                normalize(keyword), normalize(serviceType), normalize(status), pageable);
        if (result.getTotalPages() > 0 && page > result.getTotalPages()) {
            result = staffRepository.search(normalize(keyword), normalize(serviceType), normalize(status),
                    PageRequest.of(result.getTotalPages() - 1, PAGE_SIZE, pageable.getSort()));
        }
        return result;
    }

    /** 查询在职人员（供订单选择） */
    public List<Staff> listActive() {
        return staffRepository.findByStatusOrderByIdDesc("在职");
    }

    /** 按 ID 查询 */
    public Staff findById(Long id) {
        return staffRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("服务人员不存在或已被删除"));
    }

    /** 新增 / 修改 */
    public Staff save(Staff staff) {
        if (!StringUtils.hasText(staff.getStatus())) {
            staff.setStatus("在职");
        }
        return staffRepository.save(staff);
    }

    /** 删除 */
    public void delete(Long id) {
        staffRepository.deleteById(id);
    }

    /** 总数统计 */
    public long count() {
        return staffRepository.count();
    }

    private Pageable pageable(int page) {
        return PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"));
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
