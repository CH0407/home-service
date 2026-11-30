package com.jiazheng.homeservice.repository;

import com.jiazheng.homeservice.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 平台用户数据访问层
 */
public interface UserRepository extends JpaRepository<User, Long> {

    /** 按用户名查询 */
    Optional<User> findByUsername(String username);

    /** 按手机号查询 */
    Optional<User> findByPhone(String phone);

    /** 判断用户名是否已存在 */
    boolean existsByUsername(String username);

    /** 判断手机号是否已存在 */
    boolean existsByPhone(String phone);
}
