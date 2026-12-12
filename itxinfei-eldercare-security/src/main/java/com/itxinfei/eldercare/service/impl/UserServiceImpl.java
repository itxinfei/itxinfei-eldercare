package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import java.util.Map;
import java.util.stream.Collectors;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.constant.SuperConstant;
import com.itxinfei.eldercare.dto.UserDto;
import com.itxinfei.eldercare.entity.User;
import com.itxinfei.eldercare.entity.UserRole;
import com.itxinfei.eldercare.mapper.UserMapper;
import com.itxinfei.eldercare.properties.SecurityConfigProperties;
import com.itxinfei.eldercare.constant.UserCacheConstant;
import com.itxinfei.eldercare.service.RoleService;
import com.itxinfei.eldercare.service.UserRoleService;
import com.itxinfei.eldercare.service.UserService;
import com.itxinfei.eldercare.utils.BeanConv;
import com.itxinfei.eldercare.utils.DataScopeAuthHelper;
import com.itxinfei.eldercare.utils.EmptyUtil;
import com.itxinfei.eldercare.utils.NoProcessing;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.RoleVo;
import com.itxinfei.eldercare.vo.UserVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户表服务实现类
 */
@Slf4j
@Service
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final RoleService roleService;
    private final UserRoleService userRoleService;
    private final BCryptPasswordEncoder bCryptPasswordEncoder;
    private final SecurityConfigProperties securityConfigProperties;
    private final StringRedisTemplate redisTemplate;
    private final DataScopeAuthHelper dataScopeAuthHelper;

    public UserServiceImpl(UserMapper userMapper, @Lazy RoleService roleService,
                           UserRoleService userRoleService, BCryptPasswordEncoder bCryptPasswordEncoder,
                           SecurityConfigProperties securityConfigProperties, StringRedisTemplate redisTemplate,
                           DataScopeAuthHelper dataScopeAuthHelper) {
        this.userMapper = userMapper;
        this.roleService = roleService;
        this.userRoleService = userRoleService;
        this.bCryptPasswordEncoder = bCryptPasswordEncoder;
        this.securityConfigProperties = securityConfigProperties;
        this.redisTemplate = redisTemplate;
        this.dataScopeAuthHelper = dataScopeAuthHelper;
    }

    @Override
    @com.itxinfei.eldercare.base.DataScope
    public PageResponse<UserVo> findUserPage(UserDto userDto, int pageNum, int pageSize) {

        if (!EmptyUtil.isNullOrEmpty(userDto.getDeptNo())){
            userDto.setDeptNo(NoProcessing.processString(userDto.getDeptNo()));
        }

        //构建分页对象
        PageHelper.startPage(pageNum, pageSize);
        Page<User> page = userMapper.selectPage(userDto);
        PageResponse<UserVo> pageResponse = PageResponse.of(page, UserVo.class);
        if (!EmptyUtil.isNullOrEmpty(pageResponse.getRecords())){
            List<Long> userIds = pageResponse.getRecords().stream().map(UserVo::getId).collect(Collectors.toList());
            //查询对应角色
            List<RoleVo> roleVoList = roleService.findRoleVoListInUserId(userIds);

            //装配数据
            assembleUserRoles(pageResponse.getRecords(), roleVoList);
        }
        return pageResponse;
    }

    @Override
    @Transactional
    public UserVo createUser(UserDto userDto) {

        //转换UserVo为User
        User user = BeanConv.toBean(userDto, User.class);
        user.setUsername(user.getEmail());
        user.setNickName(user.getRealName());

        // 修改点：默认密码未配置时，原逻辑 getDefaulePassword() 为 null 会被 encode("null") 生成可知哈希，等同弱口令
        // 此处改为未配置则直接失败，而非静默使用 "null" 作为密码
        String defaultPassword = securityConfigProperties.getDefaulePassword();
        if (StrUtil.isBlank(defaultPassword)) {
            throw new BaseException("系统默认密码未配置，请联系管理员");
        }
        String password = bCryptPasswordEncoder.encode(defaultPassword);
        user.setPassword(password);

        int flag = userMapper.insert(user);
        if (flag==0){
            throw new BaseException("保存用户信息出错");
        }
        //保存用户角色中间表
        List<UserRole> userRoles = Lists.newArrayList();
        userDto.getRoleVoIds().forEach(r->{
            userRoles.add(UserRole.builder()
                .userId(user.getId())
                .roleId(Long.valueOf(r))
                .dataState(SuperConstant.DATA_STATE_0)
                .build());
        });
        flag = userRoleService.batchInsert(userRoles);
        if (flag==0){
            throw new BaseException("保存用户角色中间表出错");
        }

        return BeanConv.toBean(user, UserVo.class);
    }

    @Override
    @Transactional
    public Boolean updateUser(UserDto userDto) {
        // 修改点：修改用户前先校验部门归属，防止非超管员工越部门修改他人（水平越权）。
        User existing = userMapper.selectById(userDto.getId());
        if (existing == null) {
            throw new BaseException("用户不存在");
        }
        if (!dataScopeAuthHelper.canManage(existing.getDeptNo(), existing.getCreateBy())) {
            log.warn("修改用户越权拦截：操作者={}，目标用户={}，deptNo={}",
                    dataScopeAuthHelper.isAdmin() ? "admin" : (UserThreadLocal.getMgtUserId()), userDto.getId(), existing.getDeptNo());
            throw new BaseException("无权修改非本部门/非本人创建的用户，请联系上级管理员");
        }
        //转换UserVo为User
        User user = BeanConv.toBean(userDto, User.class);
        int flag = userMapper.updateByPrimaryKeySelective(user);
        if (flag==0){
            throw new BaseException("修改用户信息出错");
        }

        // 修改点：账号被禁用（dataState 非 DATA_STATE_0）时，清理其在线会话 token，
        // 避免被禁用账号凭旧 token 仍可使用系统（与 deleteUserByIds 的会话清理保持一致）。
        if (!SuperConstant.DATA_STATE_0.equals(userDto.getDataState())) {
            String username = user.getEmail();
            if (StrUtil.isNotBlank(username)) {
                clearUserOnlineToken(username, "更新用户(禁用)", userDto.getId());
            }
        }

        if (CollUtil.isNotEmpty(userDto.getRoleVoIds())) {
            //删除角色中间表
            boolean flagDel = userRoleService.deleteUserRoleByUserId(user.getId());
            if (!flagDel){
                throw new BaseException("删除角色中间表出错");
            }

            //重新保存角色中间表
            List<UserRole> userRoles = Lists.newArrayList();
            userDto.getRoleVoIds().forEach(r->{
                userRoles.add(UserRole.builder()
                        .userId(user.getId())
                        .roleId(Long.valueOf(r))
                        .dataState(SuperConstant.DATA_STATE_0)
                        .build());
            });
            flag = userRoleService.batchInsert(userRoles);
            if (flag==0){
                throw new BaseException("保存角色中间表出错");
            }
        }

        return true;
    }

    @Override
    public List<UserVo> findUserList(UserVo userVo) {
        if (!EmptyUtil.isNullOrEmpty(userVo.getDeptNo())){
            userVo.setDeptNo(NoProcessing.processString(userVo.getDeptNo()));
        }
        List<User> userList = userMapper.selectList(userVo);
        List<UserVo> userVoList = BeanConv.toBeanList(userList, UserVo.class);
        if (!EmptyUtil.isNullOrEmpty(userVoList)){
            List<Long> userIdSet = userVoList.stream().map(UserVo::getId).collect(Collectors.toList());
            //查询对应角色
            List<RoleVo> roleVoList = roleService.findRoleVoListInUserId(userIdSet);
            //装配数据
            assembleUserRoles(userVoList, roleVoList);
        }
        return userVoList;
    }

    /**
     * 为用户视图列表装配角色信息
     * 统一分页查询与列表查询的角色装配逻辑，避免重复代码
     *
     * @param userVoList 用户视图列表
     * @param roleVoList 角色视图列表（含 userId 关联）
     */
    private void assembleUserRoles(List<UserVo> userVoList, List<RoleVo> roleVoList) {
        // 修改点：性能优化。原实现为 O(N×M) 双层循环匹配 userId，当用户/角色量大时退化明显。
        // 改为先按 userId 分组为 Map，再 O(N+M) 装配，避免 N+1 式线性扫描。
        Map<Long, List<RoleVo>> roleByUserId = roleVoList.stream()
                .filter(r -> StrUtil.isNotBlank(r.getUserId()))
                .collect(Collectors.groupingBy(r -> Long.valueOf(r.getUserId())));
        userVoList.forEach(n -> {
            Set<String> roleVoIds = Sets.newHashSet();
            Set<String> roleVoLabels = Sets.newHashSet();
            List<RoleVo> matched = roleByUserId.get(n.getId());
            if (matched != null) {
                matched.forEach(r -> {
                    roleVoIds.add(String.valueOf(r.getId()));
                    roleVoLabels.add(r.getRoleName());
                });
            }
            n.setRoleVoIds(roleVoIds);
            n.setRoleLabels(roleVoLabels);
        });
    }

    @Override
    public  List<UserVo> findUserVoListByDeptNo(String deptNo) {
        return userMapper.findUserVoListByDeptNo(deptNo);
    }

    @Override
    public  List<UserVo> findUserVoListByPostNo(String postNo) {
        return userMapper.findUserVoListByPostNo(postNo);
    }

    @Override
    public List<UserVo> findUserVoListByRoleId(Long roleId) {
        return userMapper.findUserVoListByRoleId(roleId);
    }

    @Override
    public UserVo findUserVoForLogin(String username) {
        UserVo userVo = UserVo.builder()
            .username(username)
            .dataState(SuperConstant.DATA_STATE_0)
            .build();
        User user = userMapper.findUserVoForLogin(userVo);
        if (!EmptyUtil.isNullOrEmpty(user)){
            return BeanConv.toBean(user,UserVo.class);
        }
        throw new BaseException("用户名或密码错误");
    }

    @Override
    public Boolean resetPasswords(String userId) {
        // 修改点：重置密码同样需默认密码已配置，避免哈希字符串 "null"
        String defaultPassword = securityConfigProperties.getDefaulePassword();
        if (StrUtil.isBlank(defaultPassword)) {
            throw new BaseException("系统默认密码未配置，请联系管理员");
        }
        // 修改点：禁止重置超管 admin 密码，阻断"重置 admin 后以其默认密码登录"的垂直提权链
        User target = userMapper.selectById(Long.valueOf(userId));
        if (target == null) {
            throw new BaseException("用户不存在");
        }
        if ("admin".equals(target.getUsername())) {
            throw new BaseException("不允许重置管理员账号密码");
        }
        // 修改点：修复水平越权。原逻辑仅拦截 admin，未校验当前登录用户是否有权管理该目标用户。
        // 任何已登录用户可篡改 userId 重置他人密码。现补充部门归属校验：仅本人/同部门/管理员可重置。
        if (!dataScopeAuthHelper.canManage(target.getDeptNo(), target.getCreateBy())) {
            throw new BaseException("无权限重置该用户密码");
        }
        String password = bCryptPasswordEncoder.encode(defaultPassword);
        User user = User.builder().password(password).build();
        user.setId(Long.valueOf(userId));
        int flag = userMapper.updateByPrimaryKeySelective(user);
        if (flag>0){
            return true;
        }
        return false;
    }

    @Override
    public Boolean modifyPasswords(UserDto userDto) {
        // 修改点：修复越权漏洞。原逻辑直接信任前端传入的 userDto.id，
        // 任何已登录用户均可通过篡改 id 修改他人密码。
        // 现改为：强制以当前登录用户（UserThreadLocal 中的身份）为准，忽略前端传入的 id。
        String subject = UserThreadLocal.getSubject();
        if (StrUtil.isBlank(subject)) {
            throw new BaseException("登录状态已失效，请重新登录");
        }
        UserVo currentUser = JSONUtil.toBean(subject, UserVo.class);
        if (currentUser == null || currentUser.getId() == null) {
            throw new BaseException("无法获取当前登录用户信息");
        }
        // 修改点：新密码不允许为空，避免 encode(null) 抛出 NPE 或产生无效哈希
        if (StrUtil.isBlank(userDto.getPassword())) {
            throw new BaseException("新密码不能为空");
        }
        String newPassword = bCryptPasswordEncoder.encode(userDto.getPassword());
        User user = new User();
        // 只允许修改自己的密码
        user.setId(currentUser.getId());
        user.setPassword(newPassword);
        int flag = userMapper.updateByPrimaryKeySelective(user);
        return flag > 0;
    }

    @Override
    public Boolean cmodifyPasswords(UserDto userDto) {
        User user = userMapper.selectById(userDto.getId());
        if (user == null || EmptyUtil.isNullOrEmpty(user.getPassword())) {
            return false;
        }
        return bCryptPasswordEncoder.matches(userDto.getPassword(), user.getPassword());
    }

    @Override
    @Transactional
    public int deleteUserByIds(List<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return 0;
        }
        // 修改点：删除用户前先校验部门归属，防止非超管员工越部门删除他人（水平越权）。
        List<User> users = userMapper.selectUserByIds(userIds);
        if (!CollectionUtils.isEmpty(users)) {
            for (User u : users) {
                if (!dataScopeAuthHelper.canManage(u.getDeptNo(), u.getCreateBy())) {
                    log.warn("删除用户越权拦截：操作者={}，目标用户={}，deptNo={}",
                            dataScopeAuthHelper.isAdmin() ? "admin" : (UserThreadLocal.getMgtUserId()), u.getId(), u.getDeptNo());
                    throw new BaseException("无权删除非本部门/非本人创建的用户，请联系上级管理员");
                }
            }
        }
        // 修改点：删除用户前清理其在线会话 token，避免被删除/禁用用户凭旧 token 继续访问（越权风险）。
        try {
            if (!CollectionUtils.isEmpty(users)) {
                users.stream()
                        .map(User::getUsername)
                        .filter(Objects::nonNull)
                        .forEach(username -> clearUserOnlineToken(username, "删除用户", userIds));
            }
        } catch (Exception e) {
            // token 清理失败不应阻断删除主流程，仅记录告警
            log.warn("删除用户时清理在线会话 token 失败，userIds={}", userIds, e);
        }
        // 删除用户与角色关联
        userRoleService.deleteUserRoleInUserId(userIds);
        // 删除用户与岗位关联
        return userMapper.deleteUserByIds(userIds);
    }

    @Override
    public void updateIsLeaderByUserIdAndDeptNo(Long leaderId, String deptNo) {
        //根据部门编号找到对应的leader
        User user = userMapper.selectLeaderByDeptNo(deptNo);
        if(user != null){
            userMapper.clearIsLeader(user.getId());
        }
        userMapper.updateByUserIdAndLeaderId(leaderId,deptNo);

    }

    /**
     * 修改点：清理指定用户的在线会话 token（USER_TOKEN:username）。
     * 删除用户、禁用用户时调用，使旧 token 立即失效，防止越权访问。
     * token 清理失败仅记录告警，不向上抛出以免阻断主流程。
     *
     * @param username 用户名（即 userToken 缓存键的业务标识）
     * @param logLabel 操作标签（用于日志区分删除/禁用）
     * @param logParam 操作参数（用户ID或ID列表）
     */
    private void clearUserOnlineToken(String username, String logLabel, Object logParam) {
        try {
            String userTokenKey = UserCacheConstant.USER_TOKEN + username;
            if (Boolean.TRUE.equals(redisTemplate.hasKey(userTokenKey))) {
                redisTemplate.delete(userTokenKey);
            }
        } catch (Exception e) {
            log.warn("清理在线会话 token 失败（{}），username={}，param={}", logLabel, username, logParam, e);
        }
    }
}
