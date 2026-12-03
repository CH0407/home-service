package com.homeservice.repository;

import com.homeservice.entity.ServiceOrder;
import org.springframework.data.jpa.repository.JpaRepository;

/** 订单仓储。 */
public interface ServiceOrderRepository extends JpaRepository<ServiceOrder, Long> {

    boolean existsByOrderNo(String orderNo);
}
