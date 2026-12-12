package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.google.common.collect.Lists;
import com.itxinfei.eldercare.constant.SuperConstant;
import com.itxinfei.eldercare.dto.ResourceDto;
import com.itxinfei.eldercare.entity.Resource;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.ResourceMapper;
import com.itxinfei.eldercare.mapper.RoleMapper;
import com.itxinfei.eldercare.mapper.RoleResourceMapper;
import com.itxinfei.eldercare.service.ResourceService;
import com.itxinfei.eldercare.service.RoleService;
import com.itxinfei.eldercare.utils.BeanConv;
import com.itxinfei.eldercare.utils.DataScopeAuthHelper;
import com.itxinfei.eldercare.utils.EmptyUtil;
import com.itxinfei.eldercare.utils.NoProcessing;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 权限表服务实现类
 */
@Service
public class ResourceServiceImpl implements ResourceService {

    @Autowired
    ResourceMapper resourceMapper;

    @Autowired
    RoleMapper roleMapper;

    @Autowired
    RoleResourceMapper roleResourceMapper;

    @Autowired
    DataScopeAuthHelper dataScopeAuthHelper;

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
            ResourceDto resourceDto1 = ResourceDto
                    .builder()
                    .resourceName(resourceDto.getResourceName())
                    .build();
            List<Resource> resources = resourceMapper.selectList(resourceDto1);
            if (resources.size() > 0) {
                throw new BaseException("菜单名称重复");
            }

            ResourceDto resourceDto2 = ResourceDto.builder().requestPath(resourceDto.getRequestPath()).build();
            List<Resource> resources2 = resourceMapper.selectList(resourceDto2);
            if (resources2.size() > 0) {
                throw new BaseException("菜单路径重复");
            }
        }
        //转换U
        Resource resource = BeanUtil.toBean(resourceDto, Resource.class);
        String resourceNo = createResourceNo(resource.getParentResourceNo());
        resource.setResourceNo(resourceNo);
        int flag = resourceMapper.insert(resource);
        if (flag != 1) {
            throw new BaseException("保存资源信息出错");
        }
        return true;
    }

    @Override
    public Boolean updateResource(ResourceDto resourceDto) {
        //修改点：仅超级管理员可修改资源
        assertAdminOnly();
        //转换
        Resource resource = BeanUtil.toBean(resourceDto, Resource.class);
        if (resource.getDataState().equals("1")) {
            if (hasChildByMenuId(resource.getResourceNo())) {
                throw new BaseException("存在子菜单,不允许禁用");
            }
            if (checkMenuExistRole(resource.getResourceNo())) {
                throw new BaseException("菜单已分配,不允许禁用");
            }
        }
        int flag = resourceMapper.updateByPrimaryKeySelective(resource);
        if (flag == 0) {
            throw new BaseException("修改资源信息出错");
        }
        return true;
    }

    @Override
    public List<ResourceVo> findResourceList(ResourceDto resourceDto) {
        List<Resource> resourceList = resourceMapper.selectList(resourceDto);
        return BeanConv.toBeanList(resourceList, ResourceVo.class);
    }

    @Override
    public TreeVo resourceTreeVo(ResourceDto resourceDto) {

        //指定节点查询树形结构
        ResourceDto resourceDto1 = ResourceDto.builder()
                .dataState(SuperConstant.DATA_STATE_0)
                .parentResourceNo(NoProcessing.processString(SuperConstant.ROOT_PARENT_ID))
                .build();
        //数据库查询资源数据
        List<Resource> resourceList = resourceMapper.selectList(resourceDto1);
        if (EmptyUtil.isNullOrEmpty(resourceList)) {
            throw new BaseException("资源信息为定义！");
        }
        //返回的树形集合
        List<TreeItemVo> treeItemVoList = new ArrayList<>();

        //找根节点
        Resource rootResource = new Resource();
        rootResource.setResourceNo(SuperConstant.ROOT_PARENT_ID);
        rootResource.setResourceName("智慧养老院");
        //构建树形结构
        recursionTreeItem(treeItemVoList, rootResource, resourceList);
        return TreeVo.builder()
                .items(treeItemVoList)
                .build();
    }

    private void recursionTreeItem(List<TreeItemVo> treeItemVoList, Resource ResourceRoot, List<Resource> resourceList) {
        TreeItemVo treeItem = TreeItemVo.builder()
                .id(ResourceRoot.getResourceNo())
                .label(ResourceRoot.getResourceName())
                .build();
        //获得当前资源下子资源
        List<Resource> childrenResource = resourceList.stream()
                .filter(n -> n.getParentResourceNo().equals(ResourceRoot.getResourceNo()) && n.getResourceType().equals(SuperConstant.MENU))
                .collect(Collectors.toList());
        if (!EmptyUtil.isNullOrEmpty(childrenResource)) {
            List<TreeItemVo> listChildren = Lists.newArrayList();

            childrenResource.forEach(resource -> {
                this.recursionTreeItem(listChildren, resource, resourceList);
            });
            treeItem.setChildren(listChildren);
        }

        treeItemVoList.add(treeItem);
    }

    @Override
    public List<ResourceVo> findResourceVoListInRoleId(List<Long> roleIds) {
        return resourceMapper.findResourceVoListInRoleId(roleIds);
    }

    @Override
    public List<ResourceVo> findResourceVoListByUserId(Long userIdSet) {
        return resourceMapper.findResourceVoListByUserId(userIdSet);
    }

    @Override
    public String createResourceNo(String parentResourceNo) {
        ResourceDto resourceDto = ResourceDto.builder()
                .parentResourceNo(parentResourceNo)
                .build();
        List<Resource> resourceList = resourceMapper.selectList(resourceDto);
        //无下属节点则创建下属节点
        if (EmptyUtil.isNullOrEmpty(resourceList)) {
            return NoProcessing.createNo(parentResourceNo, false);

        } else { //有下属节点则累加下属节点
            Long resourceNo = resourceList.stream()
                    .map(resource -> {
                        return Long.valueOf(resource.getResourceNo());
                    })
                    .max(Comparator.comparing(i -> i)).get();
            return NoProcessing.createNo(String.valueOf(resourceNo), true);
        }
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


    /**
     * 是否存在菜单子节点
     *
     * @param menuId 菜单ID
     * @return 结果
     */
    public boolean hasChildByMenuId(String menuId) {
        int result = resourceMapper.hasChildByMenuId(menuId);
        return result > 0 ? true : false;
    }

    /**
     * 查询菜单使用数量
     *
     * @param menuId 菜单ID
     * @return 结果
     */
    public boolean checkMenuExistRole(String menuId) {
        int result = roleResourceMapper.checkMenuExistRole(menuId);
        return result > 0 ? true : false;
    }

    @Autowired
    private RoleService roleService;

    /**
     * 菜单/按钮结果本地缓存 TTL（毫秒）。后台导航频繁调用 menus()/buttons()，
     * 而其依赖的角色-资源映射极少变更，缓存可避免每次导航都查库（2 次 DB 查询）。
     * 代价：角色或资源变更后，用户侧菜单/按钮最多延迟该时长生效（管理后台可接受）。
     */
    private static final long MENU_CACHE_TTL_MS = 5L * 60 * 1000;

    private final Map<Long, MenuCacheEntry> menuCache = new ConcurrentHashMap<>(64);
    private final Map<Long, MenuCacheEntry> buttonCache = new ConcurrentHashMap<>(64);

    /**
     * 菜单/按钮缓存项（不可变，线程安全）
     */
    private static final class MenuCacheEntry {
        final List<MenuVo> value;
        final long expireAt;

        MenuCacheEntry(List<MenuVo> value, long expireAt) {
            this.value = value;
            this.expireAt = expireAt;
        }
    }

    @Override
    public List<MenuVo> menus() {
        Long mgtUserId = UserThreadLocal.getMgtUserId();
        // 修改点：菜单结果缓存，避免每次后台导航都查库（角色/资源变更后最多延迟 MENU_CACHE_TTL_MS 生效）
        if (mgtUserId != null) {
            MenuCacheEntry cached = menuCache.get(mgtUserId);
            if (cached != null && cached.expireAt > System.currentTimeMillis()) {
                return new ArrayList<>(cached.value);
            }
        }
        //查询对应角色
        List<RoleVo> roleVoList = roleService.findRoleVoListInUserId(Arrays.asList(mgtUserId));
        List<Long> roleIds = roleVoList.stream().map(RoleVo::getId).collect(Collectors.toList());
        if (CollUtil.isEmpty(roleIds)) {
            throw new BaseException("请为用户分配角色和菜单");
        }
        //查询角色对应的所有的菜单数据
        List<ResourceVo> resources = resourceMapper.findResourceVoListInRoleId(roleIds);

        List<MenuVo> list = new ArrayList<>();

        recursionMenuVo(list, resources);
        // 修改点：仅缓存成功结果，避免把"未分配角色"异常路径误缓存
        if (mgtUserId != null) {
            menuCache.put(mgtUserId, new MenuCacheEntry(new ArrayList<>(list), System.currentTimeMillis() + MENU_CACHE_TTL_MS));
        }
        return list;

    }

    /**
     *  递归按钮
     */
    public List<MenuVo> recursionMenuVo(List<MenuVo> list, List<ResourceVo> resources) {
        for (ResourceVo resource : resources) {
            if (resource.getParentResourceNo().equals(SuperConstant.ROOT_PARENT_ID)) {
                MenuVo menuVo = new MenuVo();
                menuVo.setName(resource.getResourceName());
                // 修改点：request_path 可能本身带前导 /（如 /marketing），统一归一化，避免拼出 "//marketing"
                menuVo.setPath(resource.getRequestPath() != null && resource.getRequestPath().startsWith("/")
                        ? resource.getRequestPath() : "/" + resource.getRequestPath());
                menuVo.setComponent(SuperConstant.COMPONENT_LAYOUT);

                MenuMetaVo menuMetaVo = MenuMetaVo.builder()
                        .icon(resource.getIcon())
                        .title(resource.getResourceName())
                        .build();
                menuVo.setMeta(menuMetaVo);
                menuVo.setRedirect("/" + resource.getResourceName());

                menuVo.setChildren(getChildrens(resource, resources, resource.getRequestPath()));
                list.add(menuVo);
            }
        }
        return list;
    }

    /**
     * 递归获取菜单和按钮
     *
     * @param resource
     * @param resources
     * @return
     */
    private List<MenuVo> getChildrens(ResourceVo resource, List<ResourceVo> resources, String component) {

        List<MenuVo> childrenList = Lists.newArrayList();
        for (ResourceVo resourceVo : resources) {
            if (resourceVo.getParentResourceNo().equals(resource.getResourceNo())) {
                MenuVo menuVo = new MenuVo();
                menuVo.setName(resourceVo.getResourceName());
                // 修改点：子菜单 path 应取自身 request_path；原实现先设自身、随后又覆盖为父级路径，
                // 导致前端按菜单树过滤本地路由时全部失配、侧边栏模块整体消失
                menuVo.setPath(resourceVo.getRequestPath());
                menuVo.setComponent(component + "/" + resourceVo.getRequestPath());

                MenuMetaVo menuMetaVo = MenuMetaVo.builder()
                        .icon(resourceVo.getIcon())
                        .title(resourceVo.getResourceName())
                        .build();
                menuVo.setMeta(menuMetaVo);

                menuVo.setRedirect("/" + resource.getResourceName() + "/" + resourceVo.getResourceName());

                menuVo.setChildren(getChildrens(resourceVo, resources, resource.getRequestPath()));
                childrenList.add(menuVo);
            }
        }

        return childrenList;
    }

    /**
     * 查询当前登录人的按钮
     *
     * @return
     */
    @Override
    public List<MenuVo> buttons() {
        Long mgtUserId = UserThreadLocal.getMgtUserId();
        // 修改点：按钮结果缓存，避免每次后台导航都查库
        if (mgtUserId != null) {
            MenuCacheEntry cached = buttonCache.get(mgtUserId);
            if (cached != null && cached.expireAt > System.currentTimeMillis()) {
                return new ArrayList<>(cached.value);
            }
        }
        //查询对应角色
        List<RoleVo> roleVoList = roleService.findRoleVoListInUserId(Arrays.asList(mgtUserId));
        List<Long> roleIds = roleVoList.stream().map(RoleVo::getId).collect(Collectors.toList());
        if (CollUtil.isEmpty(roleIds)) {
            throw new BaseException("请为用户分配角色和菜单");
        }
        //全部的菜单，包含了菜单和按钮
        List<ResourceVo> resources = resourceMapper.findButtonVoListInRoleId(roleIds);

        List<MenuVo> list = new ArrayList<>();
        recursionButtonVo(list, resources);
        // 修改点：仅缓存成功结果
        if (mgtUserId != null) {
            buttonCache.put(mgtUserId, new MenuCacheEntry(new ArrayList<>(list), System.currentTimeMillis() + MENU_CACHE_TTL_MS));
        }
        return list;
    }

    @Override
    public Boolean enableResource(ResourceDto resourceDto) {
        //修改点：仅超级管理员可启停资源
        assertAdminOnly();
        Resource resource = BeanUtil.toBean(resourceDto, Resource.class);
        int flag = resourceMapper.updateByPrimaryKeySelective(resource);
        return flag > 0;
    }

    /**
     *  递归按钮
     */
    public List<MenuVo> recursionButtonVo(List<MenuVo> list, List<ResourceVo> resources) {
        for (ResourceVo resource : resources) {
            if (resource.getParentResourceNo().equals(SuperConstant.ROOT_PARENT_ID)) {
                MenuVo menuVo = new MenuVo();
                menuVo.setPath(resource.getRequestPath());
                menuVo.setName(resource.getResourceName());
                menuVo.setChildren(getAllChildrens(resource, resources));
                list.add(menuVo);
            }
        }
        return list;
    }

    /**
     * 递归获取菜单和按钮
     *
     * @param resource
     * @param resources
     * @return
     */
    private List<MenuVo> getAllChildrens(ResourceVo resource, List<ResourceVo> resources) {

        List<MenuVo> childrenList = Lists.newArrayList();
        for (ResourceVo resourceVo : resources) {
            if (resourceVo.getParentResourceNo().equals(resource.getResourceNo())) {
                MenuVo menuVo = new MenuVo();
                menuVo.setPath(resourceVo.getRequestPath());
                menuVo.setName(resourceVo.getResourceName());
                menuVo.setChildren(getAllChildrens(resourceVo, resources));
                childrenList.add(menuVo);
            }
        }

        return childrenList;
    }


}
