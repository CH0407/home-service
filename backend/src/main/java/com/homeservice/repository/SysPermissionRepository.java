package com.homeservice.repository;

import com.homeservice.entity.SysPermission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 权限字典仓储。 */
public interface SysPermissionRepository extends JpaRepository<SysPermission, Long> {

    Optional<SysPermission> findByCode(String code);

    List<SysPermission> findAllByOrderByIdAsc();
}
