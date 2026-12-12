package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.constant.SuperConstant;
import com.itxinfei.eldercare.dto.DeptDto;
import com.itxinfei.eldercare.dto.PostDto;
import com.itxinfei.eldercare.entity.Dept;
import com.itxinfei.eldercare.entity.Post;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.DeptMapper;
import com.itxinfei.eldercare.mapper.PostMapper;
import com.itxinfei.eldercare.service.DeptService;
import com.itxinfei.eldercare.service.PostService;
import com.itxinfei.eldercare.utils.BeanConv;
import com.itxinfei.eldercare.utils.DataScopeAuthHelper;
import com.itxinfei.eldercare.utils.EmptyUtil;
import com.itxinfei.eldercare.utils.NoProcessing;
import com.itxinfei.eldercare.vo.DeptVo;
import com.itxinfei.eldercare.vo.PostVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 岗位表服务实现类
 */
@Service
public class PostServiceImpl implements PostService {

    @Autowired
    PostMapper postMapper;

    @Autowired
    DeptService deptService;

    @Autowired
    DeptMapper deptMapper;

    @Autowired
    DataScopeAuthHelper dataScopeAuthHelper;

    /**
     *  多条件查询岗位表分页列表
     * @param postDto 查询条件
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return Page<PostVo>
     */
    @Override
    @com.itxinfei.eldercare.base.DataScope
    public PageResponse<PostVo> findPostPage(PostDto postDto, int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        if (EmptyUtil.isNullOrEmpty(postDto.getDeptNo())){
            throw new BaseException("部门不能为空");
        }
        Page<Post> page = postMapper.selectPage(postDto);
        PageResponse<PostVo> pageResponse = PageResponse.of(page, PostVo.class);
        if (!EmptyUtil.isNullOrEmpty(pageResponse.getRecords())){
            //对应部门
            List<String> deptNos = pageResponse.getRecords().stream().map(PostVo::getDeptNo).collect(Collectors.toList());
            List<DeptVo> deptVoList = deptService.findDeptInDeptNos(deptNos);
            pageResponse.getRecords().forEach(n->{
                n.setCreateDay(LocalDateTimeUtil.format(n.getCreateTime(), "yyyy-MM-dd"));
                //装配部门
                deptVoList.forEach(d->{
                    if (n.getDeptNo().equals(d.getDeptNo())){
                        n.setDeptVo(BeanConv.toBean(d,DeptVo.class));
                    }
                });
            });
        }
        return pageResponse;
    }

    /**
     *  创建岗位表
     * @param postDto 对象信息
     * @return PostDto
     */
    @Override
    public PostVo createPost(PostDto postDto) {
        //转换PostVo为Post
        Post post = BeanUtil.toBean(postDto, Post.class);
        String postNo = createPostNo(post.getDeptNo());
        post.setPostNo(postNo);
        int flag = postMapper.insert(post);
        if (flag==0){
            throw new BaseException("保存职位信息出错");
        }
        PostVo postVoResult = BeanConv.toBean(post, PostVo.class);
        //装配部门
        DeptDto deptDto = DeptDto.builder()
                .dataState(SuperConstant.DATA_STATE_0)
                .parentDeptNo(postDto.getDeptNo()).build();
        List<Dept> deptList = deptMapper.selectList(deptDto);
        if (!EmptyUtil.isNullOrEmpty(deptList)){
            postVoResult.setDeptVo(BeanConv.toBean(deptList.get(0),DeptVo.class));
        }
        return postVoResult;
    }

    /**
     *  修改岗位表
     * @param postDto 对象信息
     * @return Boolean
     */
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
        //转换PostVo为Post
        Post post = BeanUtil.toBean(postDto, Post.class);
        if (post.getDataState().equals("1")) {
            String[] s = {""};
            s[0] = post.getPostNo();
            Integer total = checkPostHasUser(s);
            if(total>0){
                throw new BaseException("岗位已分配,不能禁用");
            }
        }
        int flag = postMapper.updateByPrimaryKey(post);
        if (flag==0){
            throw new BaseException("修改职位信息出错");
        }
        return true;
    }

    @Override
    public List<PostVo> findPostList(PostDto postDto) {

        postDto.setDataState("0");
        List<Post> postList = postMapper.selectList(postDto);
        List<PostVo> postVoList = BeanConv.toBeanList(postList, PostVo.class);
        if (!EmptyUtil.isNullOrEmpty(postVoList)){
            //对应部门
            List<String> deptNos = postVoList.stream().map(PostVo::getDeptNo).collect(Collectors.toList());
            List<DeptVo> deptVoList = deptService.findDeptInDeptNos(deptNos);
            postVoList.forEach(n->{
                //装配部门
                deptVoList.forEach(d->{
                    if (n.getDeptNo().equals(d.getDeptNo())){
                        n.setDeptVo(BeanConv.toBean(d,DeptVo.class));
                    }
                });

            });
        }
        return postVoList;
    }

    @Override
    public List<PostVo> findPostVoListByUserId(Long userId) {

        return postMapper.findPostVoListByUserId(userId);
    }

    /**
     * 创建编号
     * @param deptNo
     * @return
     */
    private String createPostNo(String deptNo) {
        PostDto postDto = PostDto.builder().deptNo(deptNo).build();
        List<Post> postList = postMapper.selectList(postDto);
        //无下属节点则创建下属节点
        if (EmptyUtil.isNullOrEmpty(postList)){
            return NoProcessing.createNo(deptNo,false);
            //有下属节点则累加下属节点
        }else {
            Long postNo = postList.stream()
                .map(post -> { return Long.valueOf(post.getPostNo());})
                .max(Comparator.comparing(i -> i)).get();
            return NoProcessing.createNo(String.valueOf(postNo),true);
        }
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
        //验证当前岗位是否被用户关联
        Integer total = checkPostHasUser(postIds);
        if(total>0){
            throw new BaseException("岗位已分配,不能删除");
        }
        return postMapper.deletePostByIds(postIds);
    }

    @Override
    public PostVo selectPostById(String postId) {
        Post post = postMapper.selectById(Long.valueOf(postId));
        return BeanConv.toBean(post, PostVo.class);
    }

    /**
     * 校验岗位是否分配用户
     * @param postIds
     * @return
     */
    public Integer checkPostHasUser(String[] postIds) {
        return postMapper.checkPostHasUser(postIds);
    }
}
