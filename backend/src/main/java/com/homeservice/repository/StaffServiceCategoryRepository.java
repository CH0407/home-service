package com.homeservice.repository;

import com.homeservice.entity.StaffServiceCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface StaffServiceCategoryRepository extends JpaRepository<StaffServiceCategory, Long> {

    boolean existsByStaffIdAndCategoryId(Long staffId, Long categoryId);

    boolean existsByStaffIdAndCategoryIdAndCredentialExpireAtNullOrCredentialExpireAtGreaterThanEqual(
            Long staffId, Long categoryId, LocalDate today);

    List<StaffServiceCategory> findByCredentialExpireAtBefore(LocalDate today);
}
