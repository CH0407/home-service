package com.homeservice.repository;

import com.homeservice.entity.SysUserPermission;
import com.homeservice.entity.SysUserPermissionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** 账号权限授权仓储。 */
public interface SysUserPermissionRepository extends JpaRepository<SysUserPermission, SysUserPermissionId> {

    boolean existsByIdUserIdAndIdPermissionId(Long userId, Long permissionId);

    /** 覆盖式授权前清空旧记录。 */
    void deleteByIdUserId(Long userId);

    /** 查询某账号被授予的权限点编码，按权限字典顺序返回。 */
    @Query("""
            select p.code from SysUserPermission up, SysPermission p
            where p.id = up.id.permissionId and up.id.userId = :userId
            order by p.id
            """)
    List<String> findPermissionCodesByUserId(@Param("userId") Long userId);
}
