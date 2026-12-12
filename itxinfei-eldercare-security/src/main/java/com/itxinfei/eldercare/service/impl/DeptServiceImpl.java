package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.google.common.collect.Lists;
import com.itxinfei.eldercare.constant.DeptCacheConstant;
import com.itxinfei.eldercare.constant.SuperConstant;
import com.itxinfei.eldercare.dto.DeptDto;
import com.itxinfei.eldercare.entity.Dept;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.DeptMapper;
import com.itxinfei.eldercare.mapper.PostMapper;
import com.itxinfei.eldercare.service.DeptService;
import com.itxinfei.eldercare.service.UserService;
import com.itxinfei.eldercare.utils.BeanConv;
import com.itxinfei.eldercare.utils.EmptyUtil;
import com.itxinfei.eldercare.utils.NoProcessing;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.vo.DeptVo;
import com.itxinfei.eldercare.vo.TreeItemVo;
import com.itxinfei.eldercare.vo.TreeVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 部门表服务实现类
 */
@Service
public class DeptServiceImpl implements DeptService {

    @Autowired
    DeptMapper deptMapper;

    @Resource
    private PostMapper postMapper;

    @Autowired
    private UserService userService;

    /**
     * @param deptDto 对象信息
     * @return DeptVo
     *  创建部门表
     */
    @Transactional
    @Override
    @Caching(evict = {@CacheEvict(value = DeptCacheConstant.LIST,allEntries = true),
            @CacheEvict(value = DeptCacheConstant.TREE,allEntries = true)})
    public Boolean createDept(DeptDto deptDto) {
        //转换deptDto为Dept
        Dept dept = BeanUtil.toBean(deptDto, Dept.class);

        //根据传递过来的父部门编号创建当前部门编号
        String deptNo = createDeptNo(dept.getParentDeptNo());
        dept.setDeptNo(deptNo);

        //保存
        int flag = deptMapper.insert(dept);
        if (flag != 1) {
            throw new BaseException("保存部门信息出错");
        }

        //如果当前leader也是其他其他部门的负责人，则清空其他部门的leader数据
        //一个人只能是一个部门的leader
        if (ObjectUtil.isNotEmpty(deptDto.getLeaderId())) {
            //根据leader查询，如果存在，则清空
            deptMapper.clearOtherDeptLeader(deptDto.getLeaderId(), deptNo);
            //在用户表设置标识，表明当前部门的leader
            userService.updateIsLeaderByUserIdAndDeptNo(deptDto.getLeaderId(), dept.getDeptNo());
        }

        return true;
    }

    /**
     * @param deptDto 对象信息
     * @return Boolean
     *  修改部门表
     */
    @Transactional
    @Caching(evict = {@CacheEvict(value = DeptCacheConstant.LIST,allEntries = true),
            @CacheEvict(value = DeptCacheConstant.TREE,allEntries = true)})
    @Override
    public Boolean updateDept(DeptDto deptDto) {
        //转换DeptVo为Dept
        Dept dept = BeanUtil.toBean(deptDto, Dept.class);

        //检验是否可以修改
        if (dept.getDataState().equals("1")) {
            if (hasChildByDeptId(dept.getDeptNo())) {
                throw new BaseException("存在下级部门,不允许禁用");
            }
            if (checkDeptExistUser(dept.getDeptNo())) {
                throw new BaseException("部门存在用户,不允许禁用");
            }
        }

        //修改
        int flag = deptMapper.updateByPrimaryKey(dept);
        if (flag == 0) {
            throw new BaseException("修改部门信息出错");
        }

        //如果当前leader也是其他其他部门的负责人，则清空其他部门的leader数据
        //一个人只能是一个部门的leader
        if (ObjectUtil.isNotEmpty(deptDto.getLeaderId())) {
            //根据leader查询，如果存在，则清空
            deptMapper.clearOtherDeptLeader(deptDto.getLeaderId(), deptDto.getDeptNo());
            //在用户表设置标识，表明当前部门的leader
            userService.updateIsLeaderByUserIdAndDeptNo(deptDto.getLeaderId(), dept.getDeptNo());
        }

        return true;
    }

    /**
     * @param deptDto 查询条件
     *  多条件查询部门表列表
     * @return: List<DeptVo>
     */
    // 修改点：缓存 key 由 #deptDto.hashCode() 改为 #deptDto.toString()——hashCode 为 32 位 int，
    // 不同查询条件存在碰撞可能（不同条件命中同一缓存返回错误数据）；toString 基于字段内容，碰撞面显著降低。
    @Cacheable(value = DeptCacheConstant.LIST,key ="#deptDto.toString()")
    @Override
    public List<DeptVo> findDeptList(DeptDto deptDto) {
        List<Dept> deptList = deptMapper.selectList(deptDto);
        List<DeptVo> deptVos = BeanConv.toBeanList(deptList, DeptVo.class);
        deptVos.forEach(v -> v.setCreateDay(LocalDateTimeUtil.format(v.getCreateTime(), "yyyy-MM-dd")));
        return deptVos;
    }


    @Override
    public List<DeptVo> findDeptInDeptNos(List<String> deptNos) {
        List<Dept> depts = deptMapper.findDeptInDeptNos(deptNos);
        return BeanConv.toBeanList(depts, DeptVo.class);
    }


    @Override
    public String createDeptNo(String parentDeptNo) {
        if (NoProcessing.processString(parentDeptNo).length() / 3 == 5) {
            throw new BaseException("部门最多4级");
        }
        DeptDto deptDto = DeptDto.builder().parentDeptNo(parentDeptNo).build();
        List<Dept> deptList = deptMapper.selectList(deptDto);
        //无下属节点则创建下属节点
        if (EmptyUtil.isNullOrEmpty(deptList)) {
            return NoProcessing.createNo(parentDeptNo, false);
            //有下属节点则累加下属节点
        } else {
            Long deptNo = deptList.stream()
                    .map(dept -> {
                        return Long.valueOf(dept.getDeptNo());
                    })
                    .max(Comparator.comparing(i -> i)).get();
            return NoProcessing.createNo(String.valueOf(deptNo), true);
        }
    }

    @Override
    public List<DeptVo> findDeptVoListInRoleId(List<Long> roleIdSet) {
        return deptMapper.findDeptVoListInRoleId(roleIdSet);
    }

    @Transactional
    @Caching(evict = {@CacheEvict(value = DeptCacheConstant.LIST,allEntries = true),
            @CacheEvict(value = DeptCacheConstant.TREE,allEntries = true)})
    @Override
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

    /**
     * 启用-禁用部门
     *
     * @param deptDto
     * @return
     */
    @Caching(evict = {@CacheEvict(value = DeptCacheConstant.LIST,allEntries = true),
            @CacheEvict(value = DeptCacheConstant.TREE,allEntries = true)})
    @Override
    public Boolean isEnable(DeptDto deptDto) {

        //查询部门
        Dept dept = deptMapper.selectByDeptNo(deptDto.getDeptNo());
        if (dept == null) {
            throw new BaseException("部门不存在");
        }
        //设置状态
        dept.setDataState(deptDto.getDataState());
        //修改
        int count = deptMapper.updateByPrimaryKey(dept);
        if (count == 0) {
            throw new BaseException("修改部门信息出错");
        }
        return true;
    }

    /**
     * 是否存在子节点
     *
     * @param deptId 部门ID
     * @return 结果
     */
    public boolean hasChildByDeptId(String deptId) {
        int result = deptMapper.hasChildByDeptId(deptId);
        return result > 0 ? true : false;
    }

    /**
     * 查询部门是否存在用户
     *
     * @param deptId 部门ID
     * @return 结果 true 存在 false 不存在
     */
    public boolean checkDeptExistUser(String deptId) {
        int result = deptMapper.checkDeptExistUser(deptId);
        return result > 0 ? true : false;
    }

    /**
     * 组织部门树形
     * @return: deptDto
     */
    @Override
    @Cacheable(value = DeptCacheConstant.TREE)
    public TreeVo deptTreeVo() {
        //根节点查询树形结构
        String parentDeptNo = SuperConstant.ROOT_DEPT_PARENT_ID;
        //指定节点查询树形结构
        DeptDto deptDto = DeptDto.builder()
                .dataState(SuperConstant.DATA_STATE_0)
                .parentDeptNo(NoProcessing.processString(parentDeptNo))
                .build();
        //查询部门列表数据
        List<Dept> deptList =  deptMapper.selectList(deptDto);

        if (EmptyUtil.isNullOrEmpty(deptList)) {
            throw new BaseException("部门数据没有定义！");
        }
        //返回的部门列表
        List<TreeItemVo> treeItemVoList = new ArrayList<>();
        //找根节点
        Dept rootDept = deptList.stream()
                .filter(d -> SuperConstant.ROOT_DEPT_PARENT_ID.equals(d.getParentDeptNo()))
                .collect(Collectors.toList()).get(0);
        //递归调用
        recursionTreeItem(treeItemVoList, rootDept, deptList);
        //返回
        return TreeVo.builder()
                .items(treeItemVoList)
                .build();
    }

    /**
     * 构建树形结构，递归调用
     * @param treeItemVoList   封装返回的对象
     * @param deptRoot  当前部门
     * @param deptList  部门列表（全部数据）
     */
    private void recursionTreeItem(List<TreeItemVo> treeItemVoList, Dept deptRoot, List<Dept> deptList) {
        //构建item对象
        TreeItemVo treeItem = TreeItemVo.builder()
                .id(deptRoot.getDeptNo())
                .label(deptRoot.getDeptName())
                .build();
        //获得当前部门下子部门
        List<Dept> childrenDept = deptList.stream()
                .filter(n -> n.getParentDeptNo().equals(deptRoot.getDeptNo()))
                .collect(Collectors.toList());
        //如果子部门不为空，则继续递归查询
        if (!EmptyUtil.isNullOrEmpty(childrenDept)) {
            //子部门列表
            List<TreeItemVo> listChildren = Lists.newArrayList();
            //继续找子部门，找不到为止
            childrenDept.forEach(dept -> {
                this.recursionTreeItem(listChildren, dept, deptList);
            });
            treeItem.setChildren(listChildren);
        }
        treeItemVoList.add(treeItem);
    }
}
