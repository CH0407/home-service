package com.homeservice.repository;

import com.homeservice.entity.StaffProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/** 服务人员认证档案仓储。 */
public interface StaffProfileRepository extends JpaRepository<StaffProfile, Long> {

    boolean existsByUserId(Long userId);

    Optional<StaffProfile> findByUserId(Long userId);

    @Query("""
            select p from StaffProfile p
            where (:identityVerified is null or p.identityVerified = :identityVerified)
              and (:qualificationVerified is null or p.qualificationVerified = :qualificationVerified)
              and (:keyword is null or exists (
                  select 1 from Staff s
                  where s.userId = p.userId
                    and (lower(s.name) like lower(concat('%', :keyword, '%'))
                         or s.phone like concat('%', :keyword, '%'))
              ))
            """)
    Page<StaffProfile> search(@Param("identityVerified") Boolean identityVerified,
                              @Param("qualificationVerified") Boolean qualificationVerified,
                              @Param("keyword") String keyword,
                              Pageable pageable);
}
