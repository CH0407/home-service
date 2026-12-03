package com.homeservice.repository;

import com.homeservice.entity.ServiceItem;
import com.homeservice.entity.enums.ServiceItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 服务项目仓储。 */
public interface ServiceItemRepository extends JpaRepository<ServiceItem, Long> {

    Optional<ServiceItem> findByCategoryIdAndName(Long categoryId, String name);

    List<ServiceItem> findByStatusOrderByIdAsc(ServiceItemStatus status);
}
