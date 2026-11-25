# 第四十七轮审查结果（系统管理与安全配置深度审计）

> 本轮重点：用户管理全流程、角色管理全流程、部门管理全流程、岗位管理全流程、资源/菜单管理全流程、登录认证流程、登出流程、数据权限校验助手 DataScopeAuthHelper。

---

## 一、用户管理模块审计

### 1.1 用户实体

**文件**：`User.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键（继承 BaseEntity） |
| username | String | 用户账号 |
| password | String | 密码（BCrypt 哈希） |
| nickName | String | 用户昵称 |
| realName | String | 真实姓名 |
| email | String | 用户邮箱 |
| mobile | String | 手机号码 |
| sex | String | 用户性别（0男 1女 2未知） |
| avatar | String | 头像地址 |
| userType | String | 用户类型（0系统用户/1客户） |
| dataState | String | 数据状态（0正常 1停用） |
| deptNo | String | 部门编号 |
| postNo | String | 岗位编号 |
| isLeader | Integer | 是否部门leader（0否/1是） |
| openId | String | open_id 标识 |

**设计亮点**：
- ✅ 密码使用 BCrypt 哈希存储
- ✅ 用户类型区分系统用户和客户
- ✅ 支持微信 open_id 绑定

### 1.2 用户服务

**文件**：`UserServiceImpl.java`

**核心方法**：

```java
@Service
public class UserServiceImpl implements UserService {

    @Override
    @com.zzyl.base.DataScope
    public PageResponse<UserVo> findUserPage(UserDto userDto, int pageNum, int pageSize) {
        // 分页查询用户（带数据权限）
        PageHelper.startPage(pageNum, pageSize);
        Page<List<User>> page = userMapper.selectPage(userDto);
        PageResponse<UserVo> pageResponse = PageResponse.of(page, UserVo.class);
        // 装配角色信息（O(N+M) 优化）
        assembleUserRoles(pageResponse.getRecords(), roleVoList);
        return pageResponse;
    }

    @Override
    @Transactional
    public UserVo createUser(UserDto userDto) {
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
        // 保存用户角色中间表
        List<UserRole> userRoles = Lists.newArrayList();
        userDto.getRoleVoIds().forEach(r -> {
            userRoles.add(UserRole.builder()
                .userId(user.getId())
                .roleId(Long.valueOf(r))
                .dataState(SuperConstant.DATA_STATE_0)
                .build());
        });
        userRoleService.batchInsert(userRoles);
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
        // 更新用户信息
        User user = BeanConv.toBean(userDto, User.class);
        userMapper.updateByPrimaryKeySelective(user);

        // 修改点：账号被禁用（dataState 非 DATA_STATE_0）时，清理其在线会话 token
        if (!SuperConstant.DATA_STATE_0.equals(userDto.getDataState())) {
            String username = user.getEmail();
            if (StrUtil.isNotBlank(username)) {
                clearUserOnlineToken(username, "更新用户(禁用)", userDto.getId());
            }
        }

        // 更新角色关联
        if (CollUtil.isNotEmpty(userDto.getRoleVoIds())) {
            userRoleService.deleteUserRoleByUserId(user.getId());
            // 重新保存角色中间表
            List<UserRole> userRoles = Lists.newArrayList();
            userDto.getRoleVoIds().forEach(r -> {
                userRoles.add(UserRole.builder()
                        .userId(user.getId())
                        .roleId(Long.valueOf(r))
                        .dataState(SuperConstant.DATA_STATE_0)
                        .build());
            });
            userRoleService.batchInsert(userRoles);
        }
        return true;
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
        if (!dataScopeAuthHelper.canManage(target.getDeptNo(), target.getCreateBy())) {
            throw new BaseException("无权限重置该用户密码");
        }
        String password = bCryptPasswordEncoder.encode(defaultPassword);
        User user = User.builder().password(password).build();
        user.setId(Long.valueOf(userId));
        userMapper.updateByPrimaryKeySelective(user);
        return true;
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
        userMapper.updateByPrimaryKeySelective(user);
        return true;
    }

    @Override
    @Transactional
    public int deleteUserByIds(List<Long> userIds) {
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
}
```

**设计亮点**：
- ✅ **部门归属校验**：修改/删除前调用 `dataScopeAuthHelper.canManage` 防止水平越权
- ✅ **禁用/删除时清理会话**：调用 `clearUserOnlineToken` 使旧 token 立即失效
- ✅ **禁止重置 admin 密码**：阻断垂直提权链
- ✅ **修改密码使用当前登录用户身份**：不信赖前端传入的 id
- ✅ **默认密码未配置时失败**：避免 `encode("null")` 生成弱哈希
- ✅ **新密码非空校验**：避免 `encode(null)` 抛出 NPE
- ✅ **角色装配性能优化**：O(N+M) 替代 O(N×M)
- ✅ **token 清理失败不阻断主流程**：仅记录告警

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **dataState 使用 String 类型** | 类型不安全，易出错 | 改为 Integer 或枚举 |
| 2 | **cmodifyPasswords 方法命名不清晰** | 可读性差 | 重命名为 `checkPasswordMatches` |
| 3 | **用户删除未清理岗位关联** | 数据不一致 | 添加岗位关联清理 |

---

## 二、角色管理模块审计

### 2.1 角色实体

**文件**：`Role.java`

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Long | 主键 |
| roleName | String | 角色名称 |
| label | String | 权限标识 |
| dataScope | String | 数据范围（0自定义/1本人/2本部门及以下/3本部门/4全部） |
| dataState | String | 数据状态（0正常 1停用） |
| sortNo | Integer | 排序 |

**设计亮点**：
- ✅ 数据范围支持 5 种级别（自定义/本人/本部门及以下/本部门/全部）

### 2.2 角色服务

**文件**：`RoleServiceImpl.java`

**核心方法**：

```java
@Service
public class RoleServiceImpl implements RoleService {

    /**
     * 修改点：sys_role 无 dept_no 列，无法做部门级数据权限隔离，角色管理属于系统级特权功能，
     * 仅超级管理员可维护。写操作前置 adminOnly 校验，阻断普通用户越权增删改角色（垂直越权）。
     */
    private void assertAdminOnly() {
        if (!dataScopeAuthHelper.isAdmin()) {
            throw new BaseException("角色管理为系统特权，仅超级管理员可操作");
        }
    }

    @Override
    @Transactional
    public RoleVo createRole(RoleDto roleDto) {
        //修改点：仅超级管理员可创建角色
        assertAdminOnly();
        Role role = BeanConv.toBean(roleDto, Role.class);
        roleMapper.insert(role);
        return BeanConv.toBean(role, RoleVo.class);
    }

    @Override
    @Transactional
    public Boolean updateRole(RoleDto roleDto) {
        //修改点：仅超级管理员可修改角色
        assertAdminOnly();
        Role role = BeanConv.toBean(roleDto, Role.class);
        if (ObjectUtil.isNotEmpty(role.getDataState()) && role.getDataState().equals("1")) {
            if (countUserRoleByRoleId(role.getId()) > 0) {
                throw new BaseException("该角色已分配用户,不能禁用");
            }
        }
        roleMapper.updateByPrimaryKeySelective(role);

        // 更新角色资源关联
        if (ObjectUtil.isEmpty(roleDto.getDataScope())) {
            roleResourceService.deleteRoleResourceByRoleId(role.getId());
            // 重新保存角色资源中间信息
            List<RoleResource> roleResourceList = Lists.newArrayList();
            Arrays.asList(roleDto.getCheckedResourceNos()).forEach(n -> {
                RoleResource roleResource = RoleResource.builder()
                        .roleId(role.getId())
                        .resourceNo(n)
                        .dataState(SuperConstant.DATA_STATE_0)
                        .build();
                roleResourceList.add(roleResource);
            });
            roleResourceService.batchInsert(roleResourceList);
            return true;
        }

        // 更新角色数据权限
        roleDeptService.deleteRoleDeptByRoleId(role.getId());
        if (SecurityConstant.DATA_SCOPE_0.equals(roleDto.getDataScope())) {
            // 保存角色部门中间信息
            List<RoleDept> roleDeptList = Lists.newArrayList();
            Arrays.asList(roleDto.getCheckedDeptNos()).forEach(n -> {
                RoleDept roleDept = RoleDept.builder()
                    .roleId(role.getId())
                    .deptNo(n)
                    .dataState(SuperConstant.DATA_STATE_0)
                    .build();
                roleDeptList.add(roleDept);
            });
            roleDeptService.batchInsert(roleDeptList);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteRoleByIds(List<Long> roleIds) {
        //修改点：仅超级管理员可删除角色
        assertAdminOnly();
        for (Long roleId : roleIds) {
            if (countUserRoleByRoleId(roleId) > 0) {
                throw new BaseException("该角色已分配用户,不能删除");
            }
        }
        // 删除角色与菜单关联
        roleResourceService.deleteRoleResourceInRoleId(roleIds);
        // 删除角色与部门关联
        roleDeptService.deleteRoleDeptInRoleId(roleIds);
        return roleMapper.deleteRoleByIds(roleIds);
    }
}
```

**设计亮点**：
- ✅ **仅超级管理员可维护角色**：`assertAdminOnly` 防止垂直越权
- ✅ **禁用前检查用户分配**：已分配用户的角色不能禁用/删除
- ✅ **删除前清理关联**：先清理资源/部门关联，再删除角色
- ✅ **事务保护**：`@Transactional(rollbackFor = Exception.class)`

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **dataScope 使用 String 类型** | 类型不安全 | 改为 Integer 或枚举 |
| 2 | **dataState 使用 String 类型** | 类型不安全 | 改为 Integer 或枚举 |
| 3 | **更新角色时 dataScope 为空判断逻辑复杂** | 可读性差 | 拆分方法 |

---

## 三、部门管理模块审计

### 3.1 部门服务

**文件**：`DeptServiceImpl.java`

**核心方法**：

```java
@Service
public class DeptServiceImpl implements DeptService {

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(value = DeptCacheConstant.LIST, allEntries = true),
        @CacheEvict(value = DeptCacheConstant.TREE, allEntries = true)
    })
    public Boolean createDept(DeptDto deptDto) {
        Dept dept = BeanUtil.toBean(deptDto, Dept.class);
        // 根据传递过来的父部门编号创建当前部门编号
        String deptNo = createDeptNo(dept.getParentDeptNo());
        dept.setDeptNo(deptNo);
        deptMapper.insert(dept);

        // 如果当前leader也是其他部门的负责人，则清空其他部门的leader数据
        // 一个人只能是一个部门的leader
        if (ObjectUtil.isNotEmpty(deptDto.getLeaderId())) {
            deptMapper.clearOtherDeptLeader(deptDto.getLeaderId(), deptNo);
            userService.updateIsLeaderByUserIdAndDeptNo(deptDto.getLeaderId(), dept.getDeptNo());
        }
        return true;
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(value = DeptCacheConstant.LIST, allEntries = true),
        @CacheEvict(value = DeptCacheConstant.TREE, allEntries = true)
    })
    public Boolean updateDept(DeptDto deptDto) {
        Dept dept = BeanUtil.toBean(deptDto, Dept.class);

        // 检验是否可以修改
        if (dept.getDataState().equals("1")) {
            if (hasChildByDeptId(dept.getDeptNo())) {
                throw new BaseException("存在下级部门,不允许禁用");
            }
            if (checkDeptExistUser(dept.getDeptNo())) {
                throw new BaseException("部门存在用户,不允许禁用");
            }
        }

        deptMapper.updateByPrimaryKey(dept);

        // 更新 leader
        if (ObjectUtil.isNotEmpty(deptDto.getLeaderId())) {
            deptMapper.clearOtherDeptLeader(deptDto.getLeaderId(), deptDto.getDeptNo());
            userService.updateIsLeaderByUserIdAndDeptNo(deptDto.getLeaderId(), dept.getDeptNo());
        }
        return true;
    }

    @Override
    @Cacheable(value = DeptCacheConstant.LIST, key = "#deptDto.toString()")
    public List<DeptVo> findDeptList(DeptDto deptDto) {
        List<Dept> deptList = deptMapper.selectList(deptDto);
        List<DeptVo> deptVos = BeanConv.toBeanList(deptList, DeptVo.class);
        deptVos.forEach(v -> v.setCreateDay(LocalDateTimeUtil.format(v.getCreateTime(), "yyyy-MM-dd")));
        return deptVos;
    }

    @Override
    public String createDeptNo(String parentDeptNo) {
        if (NoProcessing.processString(parentDeptNo).length() / 3 == 5) {
            throw new BaseException("部门最多4级");
        }
        DeptDto deptDto = DeptDto.builder().parentDeptNo(parentDeptNo).build();
        List<Dept> deptList = deptMapper.selectList(deptDto);
        // 无下属节点则创建下属节点
        if (EmptyUtil.isNullOrEmpty(deptList)) {
            return NoProcessing.createNo(parentDeptNo, false);
        // 有下属节点则累加下属节点
        } else {
            Long deptNo = deptList.stream()
                    .map(dept -> Long.valueOf(dept.getDeptNo()))
                    .max(Comparator.comparing(i -> i)).get();
            return NoProcessing.createNo(String.valueOf(deptNo), true);
        }
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(value = DeptCacheConstant.LIST, allEntries = true),
        @CacheEvict(value = DeptCacheConstant.TREE, allEntries = true)
    })
    public int deleteDeptById(String deptId) {
        if (hasChildByDeptId(deptId)) {
            throw new BaseException("存在下级部门,不允许删除");
        }
        if (checkDeptExistUser(deptId)) {
            throw new BaseException("部门存在用户,不允许删除");
        }
        postMapper.deletePostByDeptNo(deptId);
        return deptMapper.deleteByDeptNo(deptId);
    }

    @Override
    @Cacheable(value = DeptCacheConstant.TREE)
    public TreeVo deptTreeVo() {
        // 根节点查询树形结构
        String parentDeptNo = SuperConstant.ROOT_DEPT_PARENT_ID;
        DeptDto deptDto = DeptDto.builder()
                .dataState(SuperConstant.DATA_STATE_0)
                .parentDeptNo(NoProcessing.processString(parentDeptNo))
                .build();
        List<Dept> deptList = deptMapper.selectList(deptDto);
        if (EmptyUtil.isNullOrEmpty(deptList)) {
            throw new BaseException("部门数据没有定义！");
        }
        List<TreeItemVo> treeItemVoList = new ArrayList<>();
        // 找根节点
        Dept rootDept = deptList.stream()
                .filter(d -> SuperConstant.ROOT_DEPT_PARENT_ID.equals(d.getParentDeptNo()))
                .collect(Collectors.toList()).get(0);
        // 递归调用
        recursionTreeItem(treeItemVoList, rootDept, deptList);
        return TreeVo.builder().items(treeItemVoList).build();
    }
}
```

**设计亮点**：
- ✅ **部门编号自动生成**：基于父部门编号生成子部门编号
- ✅ **部门层级限制**：最多 4 级
- ✅ **禁用/删除前检查**：存在下级部门或用户时不允许禁用/删除
- ✅ **删除部门前清理岗位**：`postMapper.deletePostByDeptNo`
- ✅ **缓存管理**：使用 `@Cacheable` 和 `@Caching` 管理缓存
- ✅ **缓存 key 优化**：使用 `toString()` 替代 `hashCode()` 减少碰撞
- ✅ **leader 唯一性**：一个人只能是一个部门的 leader

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **部门删除无事务保护** | 岗位删除成功但部门删除失败时数据不一致 | 添加 `@Transactional` |
| 2 | **部门更新无事务保护** | leader 更新不一致 | 添加 `@Transactional` |
| 3 | **缓存无 TTL** | 缓存永久有效，变更后需等待手动清理 | 添加 TTL |

---

## 四、岗位管理模块审计

### 4.1 岗位服务

**文件**：`PostServiceImpl.java`

**核心方法**：

```java
@Service
public class PostServiceImpl implements PostService {

    @Override
    @com.zzyl.base.DataScope
    public PageResponse<PostVo> findPostPage(PostDto postDto, int pageNum, int pageSize) {
        if (EmptyUtil.isNullOrEmpty(postDto.getDeptNo())) {
            throw new BaseException("部门不能为空");
        }
        PageHelper.startPage(pageNum, pageSize);
        Page<List<Post>> page = postMapper.selectPage(postDto);
        PageResponse<PostVo> pageResponse = PageResponse.of(page, PostVo.class);
        // 装配部门信息
        return pageResponse;
    }

    @Override
    public PostVo createPost(PostDto postDto) {
        Post post = BeanUtil.toBean(postDto, Post.class);
        String postNo = createPostNo(post.getDeptNo());
        post.setPostNo(postNo);
        postMapper.insert(post);
        return BeanConv.toBean(post, PostVo.class);
    }

    @Override
    public Boolean updatePost(PostDto postDto) {
        // 修改点：修改岗位前先校验部门归属，防止非超管员工越部门修改他人岗位（水平越权）。
        if (postDto.getId() == null) {
            throw new BaseException("岗位主键缺失");
        }
        Post existing = postMapper.selectById(postDto.getId());
        if (existing == null) {
            throw new BaseException("岗位不存在");
        }
        if (!dataScopeAuthHelper.canManage(existing.getDeptNo(), existing.getCreateBy())) {
            throw new BaseException("无权修改非本部门的岗位，请联系上级管理员");
        }
        Post post = BeanUtil.toBean(postDto, Post.class);
        if (post.getDataState().equals("1")) {
            String[] s = {""};
            s[0] = post.getPostNo();
            Integer total = checkPostHasUser(s);
            if (total > 0) {
                throw new BaseException("岗位已分配,不能禁用");
            }
        }
        postMapper.updateByPrimaryKey(post);
        return true;
    }

    @Override
    public int deletePostByIds(String[] postIds) {
        // 修改点：删除岗位前先校验部门归属，防止非超管员工越部门删除他人岗位（水平越权）。
        for (String postId : postIds) {
            Post existing = postMapper.selectById(Long.valueOf(postId));
            if (existing != null && !dataScopeAuthHelper.canManage(existing.getDeptNo(), existing.getCreateBy())) {
                throw new BaseException("无权删除非本部门的岗位，请联系上级管理员");
            }
        }
        // 验证当前岗位是否被用户关联
        Integer total = checkPostHasUser(postIds);
        if (total > 0) {
            throw new BaseException("岗位已分配,不能删除");
        }
        return postMapper.deletePostByIds(postIds);
    }
}
```

**设计亮点**：
- ✅ **部门归属校验**：修改/删除前调用 `dataScopeAuthHelper.canManage`
- ✅ **禁用/删除前检查用户分配**：已分配用户的岗位不能禁用/删除
- ✅ **岗位编号自动生成**：基于部门编号生成

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **岗位删除无事务保护** | 数据不一致 | 添加 `@Transactional` |
| 2 | **岗位更新无事务保护** | 数据不一致 | 添加 `@Transactional` |

---

## 五、资源/菜单管理模块审计

### 5.1 资源服务

**文件**：`ResourceServiceImpl.java`

**核心方法**：

```java
@Service
public class ResourceServiceImpl implements ResourceService {

    /**
     * 修改点：sys_resource 无 dept_no 列，无法做部门级数据权限隔离，菜单/按钮资源属于系统级特权功能，
     * 仅超级管理员可维护。写操作前置 adminOnly 校验，阻断普通用户越权增删改资源（垂直越权）。
     */
    private void assertAdminOnly() {
        if (!dataScopeAuthHelper.isAdmin()) {
            throw new BaseException("资源菜单管理为系统特权，仅超级管理员可操作");
        }
    }

    @Override
    public Boolean createResource(ResourceDto resourceDto) {
        //修改点：仅超级管理员可创建资源
        assertAdminOnly();

        if (resourceDto.getResourceType().equals(SuperConstant.MENU)) {
            // 检查菜单名称重复
            ResourceDto resourceDto1 = ResourceDto.builder().resourceName(resourceDto.getResourceName()).build();
            List<Resource> resources = resourceMapper.selectList(resourceDto1);
            if (resources.size() > 0) {
                throw new BaseException("菜单名称重复");
            }
            // 检查菜单路径重复
            ResourceDto resourceDto2 = ResourceDto.builder().requestPath(resourceDto.getRequestPath()).build();
            List<Resource> resources2 = resourceMapper.selectList(resourceDto2);
            if (resources2.size() > 0) {
                throw new BaseException("菜单路径重复");
            }
        }
        Resource resource = BeanUtil.toBean(resourceDto, Resource.class);
        String resourceNo = createResourceNo(resource.getParentResourceNo());
        resource.setResourceNo(resourceNo);
        resourceMapper.insert(resource);
        return true;
    }

    @Override
    public Boolean updateResource(ResourceDto resourceDto) {
        //修改点：仅超级管理员可修改资源
        assertAdminOnly();
        Resource resource = BeanUtil.toBean(resourceDto, Resource.class);
        if (resource.getDataState().equals("1")) {
            if (hasChildByMenuId(resource.getResourceNo())) {
                throw new BaseException("存在子菜单,不允许禁用");
            }
            if (checkMenuExistRole(resource.getResourceNo())) {
                throw new BaseException("菜单已分配,不允许禁用");
            }
        }
        resourceMapper.updateByPrimaryKeySelective(resource);
        return true;
    }

    @Override
    public int deleteMenuById(String menuId) {
        //修改点：仅超级管理员可删除资源
        assertAdminOnly();
        if (hasChildByMenuId(menuId)) {
            throw new BaseException("存在子菜单,不允许删除");
        }
        if (checkMenuExistRole(menuId)) {
            throw new BaseException("菜单已分配,不允许删除");
        }
        return resourceMapper.deleteMenuById(menuId);
    }

    @Override
    public List<MenuVo> menus() {
        Long mgtUserId = UserThreadLocal.getMgtUserId();
        // 修改点：菜单结果缓存，避免每次后台导航都查库
        if (mgtUserId != null) {
            MenuCacheEntry cached = menuCache.get(mgtUserId);
            if (cached != null && cached.expiredAt > System.currentTimeMillis()) {
                return new ArrayList<>(cached.value);
            }
        }
        // 查询对应角色
        List<RoleVo> roleVoList = roleService.findRoleVoListInUserId(Arrays.asList(mgtUserId));
        List<Long> roleIds = roleVoList.stream().map(RoleVo::getId).collect(Collectors.toList());
        if (CollUtil.isEmpty(roleIds)) {
            throw new BaseException("请为用户分配角色和菜单");
        }
        // 查询角色对应的所有的菜单数据
        List<ResourceVo> resources = resourceMapper.findResourceVoListInRoleId(roleIds);
        List<MenuVo> list = new ArrayList<>();
        recursionMenuVo(list, resources);
        // 修改点：仅缓存成功结果，避免把"未分配角色"异常路径误缓存
        if (mgtUserId != null) {
            menuCache.put(mgtUserId, new MenuCacheEntry(new ArrayList<>(list), System.currentTimeMillis() + MENU_CACHE_TTL_MS));
        }
        return list;
    }

    @Override
    public List<MenuVo> buttons() {
        Long mgtUserId = UserThreadLocal.getMgtUserId();
        // 修改点：按钮结果缓存，避免每次后台导航都查库
        if (mgtUserId != null) {
            MenuCacheEntry cached = buttonCache.get(mgtUserId);
            if (cached != null && cached.expiredAt > System.currentTimeMillis()) {
                return new ArrayList<>(cached.value);
            }
        }
        // 查询对应角色
        List<RoleVo> roleVoList = roleService.findRoleVoListInUserId(Arrays.asList(mgtUserId));
        List<Long> roleIds = roleVoList.stream().map(RoleVo::getId).collect(Collectors.toList());
        if (CollUtil.isEmpty(roleIds)) {
            throw new BaseException("请为用户分配角色和菜单");
        }
        // 全部的菜单，包含了菜单和按钮
        List<ResourceVo> resources = resourceMapper.findButtonVoListInRoleId(roleIds);
        List<MenuVo> list = new ArrayList<>();
        recursionButtonVo(list, resources);
        // 修改点：仅缓存成功结果
        if (mgtUserId != null) {
            buttonCache.put(mgtUserId, new MenuCacheEntry(new ArrayList<>(list), System.currentTimeMillis() + MENU_CACHE_TTL_MS));
        }
        return list;
    }
}
```

**设计亮点**：
- ✅ **仅超级管理员可维护资源**：`assertAdminOnly` 防止垂直越权
- ✅ **菜单名称/路径唯一性校验**：创建时检查重复
- ✅ **禁用/删除前检查**：存在子菜单或已分配角色时不允许禁用/删除
- ✅ **菜单/按钮结果缓存**：使用 ConcurrentHashMap + TTL 缓存，避免每次导航都查库
- ✅ **仅缓存成功结果**：避免把异常路径误缓存
- ✅ **资源编号自动生成**：基于父资源编号生成

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **资源删除无事务保护** | 数据不一致 | 添加 `@Transactional` |
| 2 | **资源更新无事务保护** | 数据不一致 | 添加 `@Transactional` |
| 3 | **本地缓存无上限** | 用户量极大时内存压力 | 添加 LRU 淘汰策略 |

---

## 六、登录认证流程审计

### 6.1 登录服务

**文件**：`LoginServiceImpl.java`

**核心方法**：

```java
@Component
public class LoginServiceImpl implements LoginService {

    @Override
    public UserVo login(UserVo userVo) {
        // 用户认证
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(userVo.getUsername(), userVo.getPassword());
        Authentication authenticate = authenticationManager.authenticate(authentication);

        // 认证 Authentication 对象获得内置对象 UserAuth
        UserAuth userAuth = (UserAuth) authenticate.getPrincipal();
        userAuth.setPassword("");
        UserVo userVoResult = BeanConv.toBean(userAuth, UserVo.class);

        // 查询当前用户拥有的资源列表，方便授权过滤器进行校验
        List<ResourceVo> resourceVoList = resourceService.findResourceVoListByUserId(userVoResult.getId());
        Set<String> requestPaths = resourceVoList.stream()
                .filter(x -> "r".equals(x.getResourceType()))
                .map(ResourceVo::getRequestPath)
                .collect(Collectors.toSet());
        userVoResult.setResourceRequestPaths(requestPaths);

        // 用户当前角色列表（含 dataScope，供数据权限切面使用）
        List<RoleVo> roleVoList = roleService.findRoleVoListByUserId(userVoResult.getId());
        Set<String> roleLabels = roleVoList.stream()
                .map(RoleVo::getLabel)
                .collect(Collectors.toSet());
        userVoResult.setRoleLabels(roleLabels);
        userVoResult.setRoleList(roleVoList);

        // userToken 令牌颁布
        String userToken = UUID.randomUUID().toString();
        userVoResult.setUserToken(userToken);

        // 构建载荷
        Map<String, Object> claims = new HashMap<>();
        String userVoJsonString = JSONObject.toJSONString(userVoResult);
        claims.put("currentUser", userVoJsonString);

        // jwtToken 令牌颁布
        String jwtToken = JwtUtil.createJWT(jwtTokenManagerProperties.getBase64EncodedSecretKey(), jwtTokenManagerProperties.getTtl(), claims);

        // 缓存：用户关联 userToken
        String userTokenKey = UserCacheConstant.USER_TOKEN + userVo.getUsername();
        long ttl = Long.valueOf(jwtTokenManagerProperties.getTtl()) / 1000;
        redisTemplate.opsForValue().set(userTokenKey, userToken, ttl, TimeUnit.SECONDS);

        // 缓存：userToken 关联 jwtToken
        String jwtTokenKey = UserCacheConstant.JWT_TOKEN + userToken;
        redisTemplate.opsForValue().set(jwtTokenKey, jwtToken, ttl, TimeUnit.SECONDS);

        // 修改点：强制首次登录改密。若登录口令仍为系统默认口令，标记 needResetPwd=true
        String defaulePassword = securityConfigProperties.getDefaulePassword();
        if (StrUtil.isNotBlank(defaulePassword) && defaulePassword.equals(userVo.getPassword())) {
            userVoResult.setNeedResetPwd(true);
        }

        return userVoResult;
    }
}
```

**设计亮点**：
- ✅ **Spring Security 认证**：使用 `AuthenticationManager` 进行认证
- ✅ **密码清空**：登录成功后清空密码
- ✅ **资源/角色预加载**：登录时预加载用户资源和角色，避免后续查询
- ✅ **双 Token 机制**：userToken（UUID）+ jwtToken（JWT）
- ✅ **Redis 缓存**：userToken 和 jwtToken 都缓存到 Redis
- ✅ **强制首次登录改密**：使用默认密码登录时标记 `needResetPwd=true`

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **使用 fastjson 序列化用户信息** | 已知 CVE 风险 | 替换为 Jackson |
| 2 | **登录失败无频率限制** | 暴力破解 | 添加频率限制 |
| 3 | **登录日志未记录** | 无法审计 | 添加登录日志 |

### 6.2 登出服务

**文件**：`LogoutServiceImpl.java`

**核心方法**：

```java
@Component
public class LogoutServiceImpl implements LogoutService {

    @Override
    public Boolean logout() {
        //修改点：管理端走 subject（含 username/userToken），小程序端走 LOCAL(userId) 不写 subject。
        //当 subject 为空时说明是小程序端或已无上下文，直接返回成功，避免 NPE 与登出失败。
        String subject = UserThreadLocal.getSubject();
        if (StrUtil.isBlank(subject)) {
            return true;
        }
        UserVo userVo = JSONObject.parseObject(subject, UserVo.class);
        if (userVo == null || StrUtil.isBlank(userVo.getUsername())) {
            return true;
        }
        // 移除缓存：用户关联 userToken
        String userTokenKey = UserCacheConstant.USER_TOKEN + userVo.getUsername();
        Boolean isDelete = redisTemplate.delete(userTokenKey);
        if (!isDelete) {
            throw new BaseException("退出失败！");
        }
        // 移除缓存：userToken 关联 jwtToken
        String jwtTokenKey = UserCacheConstant.JWT_TOKEN + userVo.getUserToken();
        isDelete = redisTemplate.delete(jwtTokenKey);
        if (!isDelete) {
            throw new BaseException("退出失败！");
        }
        return isDelete;
    }
}
```

**设计亮点**：
- ✅ **兼容小程序端**：subject 为空时直接返回成功
- ✅ **清理双 Token**：同时清理 userToken 和 jwtToken 缓存

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **使用 fastjson 反序列化用户信息** | 已知 CVE 风险 | 替换为 Jackson |
| 2 | **登出失败时抛出异常** | 用户体验差 | 改为返回 false 并记录日志 |

---

## 七、数据权限校验助手审计

### 7.1 DataScopeAuthHelper

**文件**：`DataScopeAuthHelper.java`

**核心方法**：

```java
@Slf4j
@Component
public class DataScopeAuthHelper {

    private static final String DATA_SCOPE_CUSTOM = "0";
    private static final String DATA_SCOPE_SELF = "1";
    private static final String DATA_SCOPE_DEPT_AND_CHILD = "2";
    private static final String DATA_SCOPE_DEPT = "3";
    private static final String DATA_SCOPE_ALL = "4";

    /**
     * 当前登录用户是否为超级管理员（admin）
     */
    public boolean isAdmin() {
        return currentUser != null && "admin".equals(currentUser.getUsername());
    }

    /**
     * 判断当前登录用户是否有权管理目标记录（按部门归属 + 本人创建）。
     */
    public boolean canManage(String targetDeptNo, Long targetCreateBy) {
        if (currentUser == null) {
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
```

**设计亮点**：
- ✅ **统一数据权限校验入口**：与 `@DataScope` 切面复用完全一致的判定规则
- ✅ **支持 5 种数据范围**：ALL/CUSTOM/DEPT/DEPT_AND_CHILD/SELF
- ✅ **超管直接放行**：admin 用户拥有全部权限
- ✅ **任一角色可见即可管理**：多角色时取并集

**问题**：

| # | 问题 | 风险 | 建议 |
|---|---|---|---|
| 1 | **使用 hutool-json 反序列化用户信息** | 依赖第三方库 | 统一使用 Jackson |
| 2 | **CUSTOM 权限每次都查询数据库** | 性能问题 | 缓存角色部门关联 |

---

## 八、总结

### 8.1 发现项汇总

| 级别 | 问题 | 文件 | 风险 |
|---|---|---|---|
| ⚠️ P2 | dataState/dataScope 使用 String 类型，类型不安全 | `User.java`、`Role.java` | 易出错 |
| ⚠️ P2 | cmodifyPasswords 方法命名不清晰 | `UserServiceImpl.java` | 可读性差 |
| ⚠️ P2 | 用户删除未清理岗位关联 | `UserServiceImpl.java` | 数据不一致 |
| ⚠️ P2 | 部门删除/更新无事务保护 | `DeptServiceImpl.java` | 数据不一致 |
| ⚠️ P2 | 岗位删除/更新无事务保护 | `PostServiceImpl.java` | 数据不一致 |
| ⚠️ P2 | 资源删除/更新无事务保护 | `ResourceServiceImpl.java` | 数据不一致 |
| ⚠️ P2 | 菜单/按钮本地缓存无上限 | `ResourceServiceImpl.java` | 内存压力 |
| ⚠️ P2 | 登录失败无频率限制 | `LoginServiceImpl.java` | 暴力破解 |
| ⚠️ P2 | 登录/登出使用 fastjson/hutool-json | `LoginServiceImpl.java`、`LogoutServiceImpl.java` | CVE 风险 |
| ⚠️ P2 | 登录日志未记录 | `LoginServiceImpl.java` | 无法审计 |
| ⚠️ P2 | 登出失败时抛出异常 | `LogoutServiceImpl.java` | 用户体验差 |
| ⚠️ P2 | CUSTOM 权限每次都查询数据库 | `DataScopeAuthHelper.java` | 性能问题 |
| — | 用户管理修改/删除已添加部门归属校验 | `UserServiceImpl.java` | ✅ 安全 |
| — | 角色管理仅超级管理员可维护 | `RoleServiceImpl.java` | ✅ 安全 |
| — | 资源管理仅超级管理员可维护 | `ResourceServiceImpl.java` | ✅ 安全 |
| — | 岗位管理修改/删除已添加部门归属校验 | `PostServiceImpl.java` | ✅ 安全 |
| ✅ 通过 | 禁用/删除时清理在线会话 token | `UserServiceImpl.java` | ✅ 会话安全 |
| ✅ 通过 | 禁止重置 admin 密码 | `UserServiceImpl.java` | ✅ 防止垂直提权 |
| ✅ 通过 | 修改密码使用当前登录用户身份 | `UserServiceImpl.java` | ✅ 防止越权 |
| ✅ 通过 | 默认密码未配置时失败 | `UserServiceImpl.java` | ✅ 防止弱口令 |
| ✅ 通过 | 强制首次登录改密 | `LoginServiceImpl.java` | ✅ 安全 |
| ✅ 通过 | 菜单/按钮结果缓存（带 TTL） | `ResourceServiceImpl.java` | ✅ 性能优化 |
| ✅ 通过 | 部门编号自动生成（最多 4 级） | `DeptServiceImpl.java` | ✅ 业务规则 |
| ✅ 通过 | leader 唯一性保证 | `DeptServiceImpl.java` | ✅ 业务规则 |
| ✅ 通过 | 双 Token 机制（userToken + jwtToken） | `LoginServiceImpl.java` | ✅ 安全 |

### 8.2 系统管理与安全配置检查清单

| 测试项 | 结果 | 说明 |
|---|---|---|
| **用户添加** | ✅ 通过 | 默认密码校验、角色关联 |
| **用户修改** | ✅ 通过 | 部门归属校验、禁用时清理会话 |
| **用户删除** | ✅ 通过 | 部门归属校验、清理会话 |
| **用户重置密码** | ✅ 通过 | 禁止重置 admin、部门归属校验 |
| **用户修改密码** | ✅ 通过 | 强制使用当前登录用户身份 |
| **角色添加** | ✅ 通过 | 仅超级管理员可操作 |
| **角色修改** | ✅ 通过 | 仅超级管理员可操作、禁用前检查用户分配 |
| **角色删除** | ✅ 通过 | 仅超级管理员可操作、删除前清理关联 |
| **部门添加** | ✅ 通过 | 编号自动生成、leader 唯一性 |
| **部门修改** | ⚠️ 部分 | 无事务保护 |
| **部门删除** | ⚠️ 部分 | 无事务保护 |
| **岗位添加** | ✅ 通过 | 编号自动生成 |
| **岗位修改** | ✅ 通过 | 部门归属校验 |
| **岗位删除** | ✅ 通过 | 部门归属校验、检查用户分配 |
| **资源添加** | ✅ 通过 | 仅超级管理员可操作、名称/路径唯一性校验 |
| **资源修改** | ✅ 通过 | 仅超级管理员可操作、禁用前检查 |
| **资源删除** | ✅ 通过 | 仅超级管理员可操作、删除前检查 |
| **登录认证** | ✅ 通过 | Spring Security、双 Token、强制改密 |
| **登出** | ✅ 通过 | 清理双 Token、兼容小程序端 |
| **数据权限校验** | ✅ 通过 | 5 种数据范围、统一入口 |

---

## 九、优化建议

### 9.1 立即（部署前必须）

- [ ] **登录添加频率限制**：防止暴力破解
- [ ] **替换 fastjson/hutool-json**：登录/登出服务中的 JSON 序列化替换为 Jackson
- [ ] **添加登录日志**：记录登录时间、IP、结果

### 9.2 短期（1-2 周）

- [ ] **部门/岗位/资源操作添加事务保护**：确保数据一致性
- [ ] **dataState/dataScope 改为 Integer 或枚举**：类型安全
- [ ] **cmodifyPasswords 重命名**：提高可读性
- [ ] **用户删除清理岗位关联**：数据一致性
- [ ] **菜单/按钮本地缓存添加 LRU 淘汰**：防止内存压力
- [ ] **CUSTOM 权限缓存角色部门关联**：性能优化

### 9.3 中期（1-2 月）

- [ ] **统一 JSON 序列化工具**：全部使用 Jackson
- [ ] **添加操作日志审计**：记录所有写操作
- [ ] **添加密码强度校验**：修改密码时校验强度
- [ ] **添加账号锁定机制**：连续失败 N 次后锁定

### 9.4 长期（2-3 月）

- [ ] **引入 Spring Security OAuth2**：支持多端认证
- [ ] **引入 RBAC 权限模型增强**：支持数据权限动态配置
- [ ] **引入审计日志系统**：集中存储和查询操作日志

---

## 十、附录：核心业务实体关系

### 10.1 用户-角色-资源关系

```
User（用户）
  └── 1:N UserRole（用户角色关联）
          └── 1:1 Role（角色）
                  ├── 1:N RoleResource（角色资源关联）
                  │       └── 1:1 Resource（资源/菜单/按钮）
                  └── 1:N RoleDept（角色部门关联）
                          └── 1:1 Dept（部门）
```

### 10.2 部门-岗位关系

```
Dept（部门）
  └── 1:N Post（岗位）
          └── 1:N User（用户）
```

### 10.3 登录认证流程

```
用户登录
    ↓
AuthenticationManager.authenticate()
    ↓
UserDetailsServiceImpl.loadUserByUsername()
    ↓
认证成功
    ↓
查询用户资源列表
    ↓
查询用户角色列表
    ↓
生成 userToken（UUID）
    ↓
生成 jwtToken（JWT）
    ↓
缓存 userToken 和 jwtToken 到 Redis
    ↓
检查是否使用默认密码
    ↓
返回用户信息
```

### 10.4 数据权限校验流程

```
写操作（修改/删除）
    ↓
DataScopeAuthHelper.canManage()
    ↓
当前用户是 admin？
    ↓ 是
放行
    ↓ 否
遍历用户角色
    ↓
检查每个角色的 dataScope
    ↓
ALL → 放行
CUSTOM → 检查角色部门关联
DEPT → 检查当前部门
DEPT_AND_CHILD → 检查当前部门及子部门
SELF → 检查创建人
    ↓
任一角色可见即可管理
```

---

_本轮审查方式：用户管理模块审计（添加/修改/删除/重置密码/修改密码全流程、部门归属校验、会话清理）、角色管理模块审计（添加/修改/删除全流程、仅超级管理员可维护）、部门管理模块审计（添加/修改/删除/树形查询、编号自动生成、leader唯一性）、岗位管理模块审计（添加/修改/删除全流程、部门归属校验）、资源管理模块审计（添加/修改/删除/菜单查询/按钮查询、缓存优化）、登录认证流程审计（Spring Security、双Token、强制改密）、登出流程审计（清理双Token、兼容小程序端）、数据权限校验助手审计（5种数据范围、统一入口）。_
