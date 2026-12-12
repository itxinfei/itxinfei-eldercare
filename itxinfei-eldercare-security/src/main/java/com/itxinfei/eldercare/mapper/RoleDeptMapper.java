package com.itxinfei.eldercare.mapper;

import com.itxinfei.eldercare.entity.RoleDept;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface RoleDeptMapper {

    int insertSelective(RoleDept record);

    int updateByPrimaryKeySelective(RoleDept record);

    int batchInsert(@Param("list") List<RoleDept> list);

    int deleteRoleDeptByRoleId(@Param("roleId") Long roleId);

    int deleteRoleDeptInRoleId(@Param("roleIds") List<Long> roleIds);

    List<RoleDept> selectInRoleIds(@Param("roleIds") List<Long> roleIds);

    /**
     * 根据角色ID查询其自定义数据权限下授权的部门编号集合（CUSTOM 权限使用）
     *
     * @param roleId 角色ID
     * @return 授权部门编号列表（可能为 null）
     */
    List<String> findDeptNosByRoleId(@Param("roleId") Long roleId);
}
