package com.homeservice.repository;

import com.homeservice.entity.SysUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** 账号仓储。 */
public interface SysUserRepository extends JpaRepository<SysUser, Long> {

    Optional<SysUser> findByUsername(String username);

    Optional<SysUser> findByPhone(String phone);

    Optional<SysUser> findByUsernameOrPhone(String username, String phone);

    boolean existsByUsername(String username);

    boolean existsByPhone(String phone);
}
