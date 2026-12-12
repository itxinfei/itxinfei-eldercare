package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.MemberElderDto;
import com.itxinfei.eldercare.entity.MemberElder;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.MemberElderMapper;
import com.itxinfei.eldercare.service.ElderService;
import com.itxinfei.eldercare.service.MemberElderService;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.MemberElderVo;
import com.itxinfei.eldercare.vo.retreat.ElderVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * 客户老人关联 Service 实现类
 */
@Slf4j
@Service
public class MemberElderServiceImpl implements MemberElderService {

    @Autowired
    private MemberElderMapper memberElderMapper;

    @Resource
    private ElderService elderService;

    /**
     * 添加客户老人关联
     * @param memberElder 客户老人关联实体
     */
    @Override
    public void add(MemberElderDto memberElder) {

        ElderVo elder = elderService.selectByIdCard(memberElder.getIdCard(), memberElder.getName());
        if (elder == null || !elder.getStatus().equals(1)) {
            throw new BaseException("老人不存在");
        }

        Long currentUserId = UserThreadLocal.getUserId();
        // 修改点：用显式查询判重，替代原来的 catch(Exception) 判重。
        // 原写法会把数据库连接异常、字段超长等真实故障统一吞成「已绑定过此家人」，
        // 掩盖故障且误导用户。唯一索引冲突仍保留兜底捕获。
        List<MemberElder> bound = memberElderMapper.listByMemberId(currentUserId);
        boolean duplicated = bound != null && bound.stream()
                .anyMatch(v -> elder.getId().equals(v.getElderId()));
        if (duplicated) {
            throw new BaseException("已绑定过此家人");
        }

        MemberElder memberElder1 = BeanUtil.toBean(memberElder, MemberElder.class);
        memberElder1.setMemberId(currentUserId);
        memberElder1.setElderId(elder.getId());
        try {
            memberElderMapper.add(memberElder1);
        } catch (DuplicateKeyException e) {
            // 并发下唯一索引兜底
            log.warn("重复绑定家人被唯一索引拦截, memberId={}, elderId={}", currentUserId, elder.getId());
            throw new BaseException("已绑定过此家人");
        }
    }

    /**
     * 修改点：更新客户老人关联前校验归属，防止越权篡改他人绑定关系（IDOR）。
     * @param memberElder 客户老人关联实体
     */
    @Override
    public void update(MemberElderDto memberElder) {
        Long currentUserId = UserThreadLocal.getUserId();
        MemberElder exist = memberElderMapper.getById(memberElder.getId());
        if (exist == null) {
            throw new BaseException("家人关系不存在");
        }
        if (!currentUserId.equals(exist.getMemberId())) {
            throw new BaseException("无权操作该家人关系");
        }
        MemberElder memberElder1 = BeanUtil.toBean(memberElder, MemberElder.class);
        memberElder1.setMemberId(currentUserId);
        // 修改点：禁止通过 update 变更 elderId。
        // 下游账单、健康数据、订单等模块都以 member_elder 作为归属信任源，
        // 若允许把已合法绑定关系的 elderId 改成任意他人 id，等于绕过全部 IDOR 治理，
        // 直接获得他人隐私数据访问权。这里强制回填为原绑定的 elderId。
        memberElder1.setElderId(exist.getElderId());
        memberElderMapper.update(memberElder1);
    }

    /**
     * 修改点：删除客户老人关联前校验归属，防止越权删除他人绑定关系（IDOR）。
     * @param id 客户老人关联ID
     */
    @Override
    public void deleteById(Long id) {
        assertOwnedByCurrentMember(id);
        memberElderMapper.deleteById(id);
    }

    /**
     * 修改点：获取客户老人关联前校验归属，防止越权查看他人绑定关系（IDOR）。
     * @param id 客户老人关联ID
     * @return 客户老人关联实体
     */
    @Override
    public MemberElderVo getById(Long id) {
        MemberElder byId = memberElderMapper.getById(id);
        if (byId == null) {
            throw new BaseException("家人关系不存在");
        }
        if (!UserThreadLocal.getUserId().equals(byId.getMemberId())) {
            throw new BaseException("无权查看该家人关系");
        }
        return BeanUtil.toBean(byId, MemberElderVo.class);
    }

    /**
     * 校验指定家人关系是否属于当前登录会员，不属于则抛出越权异常。
     * @param id 客户老人关联ID
     */
    private void assertOwnedByCurrentMember(Long id) {
        MemberElder exist = memberElderMapper.getById(id);
        if (exist == null) {
            throw new BaseException("家人关系不存在");
        }
        if (!UserThreadLocal.getUserId().equals(exist.getMemberId())) {
            throw new BaseException("无权操作该家人关系");
        }
    }

    /**
     * 根据客户ID获取客户老人关联列表
     * @param memberId 客户ID
     * @return 客户老人关联列表
     */
    @Override
    public List<MemberElderVo> listByMemberId(Long memberId) {
        List<MemberElder> memberElders = memberElderMapper.listByMemberId(memberId);
        return BeanUtil.copyToList(memberElders, MemberElderVo.class);
    }

    /**
     * 根据老人ID获取客户老人关联列表
     * @param elderId 老人ID
     * @return 客户老人关联列表
     */
    @Override
    public List<MemberElderVo> listByElderId(Long elderId) {
        List<MemberElder> memberElders = memberElderMapper.listByElderId(elderId);
        return BeanUtil.copyToList(memberElders, MemberElderVo.class);
    }

    /**
     * 分页查询客户老人关联列表
     * @param memberId 客户ID
     * @param elderId 老人ID
     * @param pageNum 当前页码
     * @param pageSize 每页显示数量
     * @return 分页结果
     */
    @Override
    public PageResponse<MemberElderVo> listByPage(Long memberId, Long elderId, Integer pageNum, Integer pageSize) {
        // 修改点：强制以当前登录会员为查询维度，忽略前端传入的 memberId。
        // 原实现只在 memberId 为空时才回填当前用户，传他人 memberId 即可分页查看
        // 别人的家人绑定关系（含老人 id），构成越权与隐私泄露。
        Long currentUserId = UserThreadLocal.getUserId();
        if (ObjectUtil.isEmpty(currentUserId)) {
            throw new BaseException("未登录，无法查询家人列表");
        }
        if (!ObjectUtil.isEmpty(memberId) && !currentUserId.equals(memberId)) {
            log.warn("拦截越权查询家人列表：currentUserId={}, 请求 memberId={}", currentUserId, memberId);
        }
        PageHelper.startPage(pageNum, pageSize);
        Page<MemberElder> page = memberElderMapper.listByCondition(currentUserId, elderId);
        return PageResponse.of(page,  MemberElderVo.class);
    }

    @Override
    public List<MemberElderVo> my() {
        Long userId = UserThreadLocal.getUserId();
        return listByMemberId(userId);
    }

}

