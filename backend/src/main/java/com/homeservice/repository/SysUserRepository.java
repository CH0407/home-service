package com.homeservice.repository;

import com.homeservice.entity.SysUser;
import com.homeservice.entity.enums.UserRole;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;

/** 账号仓储。 */
public interface SysUserRepository extends JpaRepository<SysUser, Long> {

    Optional<SysUser> findByUsername(String username);

    Optional<SysUser> findByPhone(String phone);

    Optional<SysUser> findByUsernameOrPhone(String username, String phone);

    boolean existsByUsername(String username);

    boolean existsByPhone(String phone);

    /** 下单时锁定客户行，串行化同一客户的重复单与时段冲突校验。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from SysUser u where u.id = :id")
    Optional<SysUser> findByIdForUpdate(@Param("id") Long id);

    List<SysUser> findByRoleAndStatus(UserRole role, com.homeservice.entity.enums.UserStatus status);

    /** 按角色分页检索，keyword 匹配用户名/昵称/手机号。 */
    @Query("""
            select u from SysUser u
            where u.role = :role and (:keyword is null
                or lower(u.username) like lower(concat('%', :keyword, '%'))
                or lower(u.nickname) like lower(concat('%', :keyword, '%'))
                or u.phone like concat('%', :keyword, '%'))
            """)
    Page<SysUser> searchByRole(@Param("role") UserRole role, @Param("keyword") String keyword,
                               Pageable pageable);
}
