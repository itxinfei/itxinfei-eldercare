package com.itxinfei.xfyl.service;

import com.itxinfei.xfyl.entity.RoleDept;
import com.itxinfei.xfyl.vo.DataSecurity;
import com.itxinfei.xfyl.vo.RoleVo;

import java.util.List;

/**
 *  角色部门关联表
 */
public interface RoleDeptService {

    /***
     *  批量保存
     * @param roleDeptList
     * @return
     */
    int batchInsert(List<RoleDept> roleDeptList);

    /***
     *  删除角色对应数据权限
     * @param roleId
     * @return
     */
    Boolean deleteRoleDeptByRoleId(Long roleId);

    /***
     *  批量删除
     * @param roleIds
     * @return
     */
    Boolean deleteRoleDeptInRoleId(List<Long> roleIds);

}
