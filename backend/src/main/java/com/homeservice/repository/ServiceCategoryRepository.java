package com.homeservice.repository;

import com.homeservice.entity.ServiceCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 服务分类仓储。 */
public interface ServiceCategoryRepository extends JpaRepository<ServiceCategory, Long> {

    Optional<ServiceCategory> findByName(String name);

    List<ServiceCategory> findAllByEnabledTrueOrderBySortOrderAscIdAsc();

    List<ServiceCategory> findAllByOrderBySortOrderAscIdAsc();

    boolean existsByName(String name);
}
