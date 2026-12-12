package com.itxinfei.eldercare.service.impl;

import com.itxinfei.eldercare.entity.AccraditationRecord;
import com.itxinfei.eldercare.mapper.AccraditationRecordMapper;
import com.itxinfei.eldercare.mapper.UserRoleMapper;
import com.itxinfei.eldercare.service.AccraditationRecordService;
import com.itxinfei.eldercare.utils.ClientIpUtil;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.vo.RecoreVo;
import com.itxinfei.eldercare.vo.UserRoleVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * @author itxinfei-eldercare
 */

@Service
@Transactional
@Slf4j
public class AccraditationRecordServiceImpl implements AccraditationRecordService {

    private static final String RECORD_STEP_NO_PRE = "RECORD:";

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    @Autowired
    private AccraditationRecordMapper accraditationRecordMapper;

    @Autowired
    private UserRoleMapper userRoleMapper;

    @Autowired
    private HttpServletRequest request;

    /**
     * 保存操作记录
     *
     * @param recoreVo
     */
    @Override
    public void insert(RecoreVo recoreVo) {
        //记录操作记录
        AccraditationRecord accraditationRecord = new AccraditationRecord();
        accraditationRecord.setApproverId(recoreVo.getUserId());
        accraditationRecord.setBussniessId(recoreVo.getId());
        accraditationRecord.setCreateTime(LocalDateTime.now());
        accraditationRecord.setType(recoreVo.getType());
        accraditationRecord.setOpinion(recoreVo.getOption());
        accraditationRecord.setApproverName(recoreVo.getRealName());
        accraditationRecord.setCurrentStep(recoreVo.getStep());
        accraditationRecord.setAuditStatus(recoreVo.getStatus());
        accraditationRecord.setHandleType(recoreVo.getHandleType());
        // 修改点：Redis 步骤号 key 由 RECORD:{业务id} 改为 RECORD:{业务类型}:{业务id}——
        // 原 key 不含业务类型，leave/retreat/check_in 三类业务 id 重叠时步骤号互相串号、跳号
        // （如退住 id=1 与请假 id=1 共用计数器，第二个业务首次操作拿到 stepNo=2）。
        String stepNoKey = RECORD_STEP_NO_PRE + recoreVo.getType() + ":" + recoreVo.getId();
        accraditationRecord.setStepNo(redisTemplate.boundValueOps(stepNoKey).increment());
        // 修改点：Redis 步骤号 key 加 30 天 TTL——原实现无过期时间，流程结束后 key 永驻。
        redisTemplate.expire(stepNoKey, 30, TimeUnit.DAYS);

        if (ObjectUtil.isNotEmpty(recoreVo.getNextAssignee())) {
            //查询下一个审核人的姓名和角色
            List<UserRoleVo> userRoleVoList = userRoleMapper.selectByUserId(recoreVo.getNextAssignee());
            // 修改点：用户未配置角色时不再 return——原实现 return 导致审批记录丢失但流程已推进
            // （数据不一致）。改为跳过角色信息设置，继续落库审批记录。
            if (ObjectUtil.isEmpty(userRoleVoList)) {
                log.warn("用户未配置角色，跳过下一个审核人信息设置，userId={}", recoreVo.getNextAssignee());
            } else {
            //待办任务，下个节点审核人 设置下个操作人--->护理部主管
            UserRoleVo userRoleVo = userRoleVoList.get(0);

            //审核记录，设置下个节点审核人的角色和用户名
            accraditationRecord.setNextApprover(userRoleVo.getUserName());
            String name = userRoleVo.getRoleName();
            accraditationRecord.setNextApproverRole(name);
            accraditationRecord.setNextApproverId(userRoleVo.getId());
            accraditationRecord.setNextStep(recoreVo.getNextStep());
            }
        }

        String clientIP = ClientIpUtil.clientIp(request);
        accraditationRecord.setApproverNameRole(clientIP);
        //保存审核（操作）记录
        accraditationRecordMapper.insert(accraditationRecord);
    }
}
