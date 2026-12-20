package com.homeservice.repository;

import com.homeservice.entity.UserCoupon;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 投诉补偿优惠券仓储。 */
public interface UserCouponRepository extends JpaRepository<UserCoupon, Long> {

    boolean existsByComplaintId(Long complaintId);

    List<UserCoupon> findByUserIdOrderByIssuedAtDesc(Long userId);
}
