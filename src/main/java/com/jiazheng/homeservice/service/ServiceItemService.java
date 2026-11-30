package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.entity.ServiceItem;
import com.jiazheng.homeservice.repository.ServiceItemRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 服务项目业务层
 */
@Service
@Transactional
public class ServiceItemService {

    /** 每页记录数 */
    public static final int PAGE_SIZE = 10;

    private final ServiceItemRepository itemRepository;

    public ServiceItemService(ServiceItemRepository itemRepository) {
        this.itemRepository = itemRepository;
    }

    /** 多条件分页查询，空条件不参与过滤（按 ID 倒序） */
    public Page<ServiceItem> search(String keyword, String category, String status, int page) {
        Pageable pageable = pageable(page);
        Page<ServiceItem> result = itemRepository.search(
                normalize(keyword), normalize(category), normalize(status), pageable);
        if (result.getTotalPages() > 0 && page > result.getTotalPages()) {
            result = itemRepository.search(normalize(keyword), normalize(category), normalize(status),
                    PageRequest.of(result.getTotalPages() - 1, PAGE_SIZE, pageable.getSort()));
        }
        return result;
    }

    /** 查询已上架项目（供订单 / 预约选择） */
    public List<ServiceItem> listActive() {
        return itemRepository.findByStatusOrderByIdDesc("上架");
    }

    /** 按 ID 查询 */
    public ServiceItem findById(Long id) {
        return itemRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("服务项目不存在或已下架"));
    }

    /** 新增 / 修改 */
    public ServiceItem save(ServiceItem item) {
        if (!StringUtils.hasText(item.getStatus())) {
            item.setStatus("上架");
        }
        if (!StringUtils.hasText(item.getUnit())) {
            item.setUnit("次");
        }
        return itemRepository.save(item);
    }

    /** 删除 */
    public void delete(Long id) {
        itemRepository.deleteById(id);
    }

    /** 总数统计 */
    public long count() {
        return itemRepository.count();
    }

    private Pageable pageable(int page) {
        return PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"));
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
