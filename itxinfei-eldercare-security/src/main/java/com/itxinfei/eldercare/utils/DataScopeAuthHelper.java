package com.itxinfei.eldercare.utils;

import cn.hutool.json.JSONUtil;
import com.itxinfei.eldercare.mapper.RoleDeptMapper;
import com.itxinfei.eldercare.vo.RoleVo;
import com.itxinfei.eldercare.vo.UserVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 写操作数据权限校验助手
 *
 * 修改点：用于管理端写操作（修改/删除）前的部门归属越权校验。
 * 原 @DataScope 切面仅作用于查询 SQL，写操作完全信任前端传入的 id，导致非超管员工可越部门修改/删除他人数据（水平越权）。
 * 本助手复用与 DataScopeAspect 完全一致的数据权限判定规则：
 *   - 超管（username==admin）或拥有 ALL 权限：可见/可管理全部。
 *   - DEPT：仅当前部门。
 *   - DEPT_AND_CHILD：当前部门及以下（dept_no 前缀匹配）。
 *   - CUSTOM：角色在 sys_role_dept 中授权的部门集合。
 *   - SELF：仅本人创建（create_by == 当前用户 id）。
 * 任一角色可见即可管理，全部不可见则拒绝。
 */
@Slf4j
@Component
public class DataScopeAuthHelper {

    private static final String DATA_SCOPE_CUSTOM = "0";
    private static final String DATA_SCOPE_SELF = "1";
    private static final String DATA_SCOPE_DEPT_AND_CHILD = "2";
    private static final String DATA_SCOPE_DEPT = "3";
    private static final String DATA_SCOPE_ALL = "4";

    private final RoleDeptMapper roleDeptMapper;
    private final UserVo currentUser;

    public DataScopeAuthHelper(RoleDeptMapper roleDeptMapper) {
        this.roleDeptMapper = roleDeptMapper;
        String subject = UserThreadLocal.getSubject();
        this.currentUser = (subject == null) ? null : JSONUtil.toBean(subject, UserVo.class);
    }

    /**
     * 当前登录用户是否为超级管理员。
     *
     * 修改点：原实现按 username=="admin" 硬编码判定，而库中超管账号为 admin@qq.com
     * （角色 label=admin、data_scope=4），导致超管实际未获全权限、每个新接口都需逐条登记资源。
     * 改为按「角色 label」数据驱动判定：label 由 sys_role.label 后台维护，符合「所有设置尽量后台可修改」。
     * 兼容旧口径：若 roleLabels 为空（老 token/异常数据）则回退 username=="admin"。
     */
    public boolean isAdmin() {
        if (currentUser == null) {
            return false;
        }
        Set<String> labels = currentUser.getRoleLabels();
        if (labels != null && !labels.isEmpty()) {
            return labels.contains("admin");
        }
        return "admin".equals(currentUser.getUsername());
    }

    /**
     * 判断当前登录用户是否有权管理目标记录（按部门归属 + 本人创建）。
     *
     * @param targetDeptNo   目标记录的部门编号（可为 null，表示无部门约束时由调用方自行判断）
     * @param targetCreateBy 目标记录的创建人 id（SELF 权限时使用，可为 null）
     * @return true 表示有权管理，false 表示越权
     */
    public boolean canManage(String targetDeptNo, Long targetCreateBy) {
        if (currentUser == null) {
            // 登录态缺失，交由上层统一拦截，这里保守判为无权限，由调用方抛异常
            return false;
        }
        // 超管直接放行
        if (isAdmin()) {
            return true;
        }
        List<RoleVo> roles = currentUser.getRoleList();
        if (roles == null || roles.isEmpty()) {
            return false;
        }
        for (RoleVo role : roles) {
            if (canManageByRole(role, targetDeptNo, targetCreateBy)) {
                return true;
            }
        }
        return false;
    }

    private boolean canManageByRole(RoleVo role, String targetDeptNo, Long targetCreateBy) {
        String dataScope = role.getDataScope();
        if (DATA_SCOPE_ALL.equals(dataScope)) {
            return true;
        }
        if (DATA_SCOPE_CUSTOM.equals(dataScope)) {
            List<String> authDepts = roleDeptMapper.findDeptNosByRoleId(role.getId());
            return authDepts != null && targetDeptNo != null && authDepts.contains(targetDeptNo);
        }
        if (DATA_SCOPE_DEPT.equals(dataScope)) {
            return targetDeptNo != null && targetDeptNo.equals(currentUser.getDeptNo());
        }
        if (DATA_SCOPE_DEPT_AND_CHILD.equals(dataScope)) {
            if (targetDeptNo == null || currentUser.getDeptNo() == null) {
                return false;
            }
            String parentNo = NoProcessing.processString(currentUser.getDeptNo());
            return targetDeptNo.equals(currentUser.getDeptNo())
                    || targetDeptNo.startsWith(parentNo);
        }
        if (DATA_SCOPE_SELF.equals(dataScope)) {
            return targetCreateBy != null && targetCreateBy.equals(currentUser.getId());
        }
        return false;
    }
}
