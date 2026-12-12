package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.alibaba.fastjson.JSON;
import com.itxinfei.eldercare.constant.AccraditationRecordConstant;
import com.itxinfei.eldercare.dto.BedDto;
import com.itxinfei.eldercare.dto.CheckInConfigDto;
import com.itxinfei.eldercare.entity.Bed;
import com.itxinfei.eldercare.entity.CheckIn;
import com.itxinfei.eldercare.entity.CheckInConfig;
import com.itxinfei.eldercare.entity.Elder;
import com.itxinfei.eldercare.entity.User;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.BedMapper;
import com.itxinfei.eldercare.mapper.CheckInConfigMapper;
import com.itxinfei.eldercare.mapper.CheckInMapper;
import com.itxinfei.eldercare.mapper.ElderMapper;
import com.itxinfei.eldercare.service.AccraditationRecordService;
import com.itxinfei.eldercare.service.ActFlowCommService;
import com.itxinfei.eldercare.service.BedService;
import com.itxinfei.eldercare.service.CheckInConfigService;
import com.itxinfei.eldercare.utils.CodeUtil;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.utils.RecoreVoBuilder;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.BedVo;
import com.itxinfei.eldercare.vo.RecoreVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.extern.slf4j.Slf4j;

import jakarta.annotation.Resource;


@Service
@Slf4j
public class CheckInConfigServiceImpl implements CheckInConfigService {

    @Resource
    private CheckInConfigMapper checkInConfigMapper;

    @Resource
    private BedMapper bedMapper;

    @Autowired
    private ActFlowCommService actFlowCommService;

    @Autowired
    private AccraditationRecordService accraditationRecordService;

    @Autowired
    private CheckInMapper checkInMapper;

    @Autowired
    private ElderMapper elderMapper;

    @Resource
    private BedService bedService;

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    /**
     * 根据老人ID查询当前入住配置
     * @param elderId 老人ID
     * @return CheckInConfig
     */
    @Override
    public CheckInConfig findCurrentConfigByElderId(Long elderId) {
        return checkInConfigMapper.findCurrentConfigByElderId(elderId);
    }

    /**
     * 入住选择配置
     *
     * @param checkInConfigDto 入住选择配置
     * @return 受影响的行数
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int checkIn(CheckInConfigDto checkInConfigDto) {

        if (checkInConfigDto.getCheckInStartTime().isAfter(checkInConfigDto.getCostStartTime())
                || checkInConfigDto.getCheckInEndTime().isBefore(checkInConfigDto.getCostEndTime()))  {
            throw new BaseException("费用期限应该在入住期限内");
        }
        // 入住配置
        CheckInConfig checkInConfig = BeanUtil.toBean(checkInConfigDto, CheckInConfig.class);
        //查询选择的床位
        BedVo bedById = bedService.getBedById(checkInConfigDto.getBedId());
        // 修改点：床位不存在时直接拦截，避免 NPE
        if (bedById == null) {
            throw new BaseException("床位不存在");
        }

        // 床位占用校验（防并发"一床两卖"）。原实现只查床位是否存在、随后无条件 update 成预定中，
        // 两个并发入住请求会同时读到空闲床位并各自置位。现按当前状态分流：
        // - 已入住(1)：直接拒绝；
        // - 预定中(2)：仅当该老人此前已预定同一床位（修改配置/重复提交）才幂等放行，否则拒绝；
        // - 空闲(0)：走原子条件更新 tryOccupyBed，由数据库行锁保证并发只有一个成功。
        Long elderId = checkInConfig.getElderId();
        Integer currentBedStatus = bedById.getBedStatus();
        if (currentBedStatus != null && currentBedStatus == 1) {
            throw new BaseException("床位已入住，请重新选择床位");
        }
        if (currentBedStatus != null && currentBedStatus == 2) {
            CheckInConfig existingConfig = checkInConfigMapper.findCurrentConfigByElderId(elderId);
            boolean ownedBySelf = existingConfig != null
                    && bedById.getBedNumber().equals(existingConfig.getBedNo());
            if (!ownedBySelf) {
                throw new BaseException("床位已被其他客户预定，请重新选择床位");
            }
        } else {
            // 空闲床位原子抢占；返回 0 说明并发下已被他人抢走（或床位状态异常）
            if (bedService.tryOccupyBed(bedById.getId(), UserThreadLocal.getMgtUserId()) == 0) {
                throw new BaseException("床位刚被其他客户抢走，请重新选择床位");
            }
        }

        //入住配置中设置床位号
        checkInConfig.setBedNo(bedById.getBedNumber());
        //组装床位信息，方便前端展示和回显 拼接规则：   楼层id:房间id:床位id:楼层名称:入住编码
        checkInConfig.setRemark(checkInConfigDto.getFloorId() + ":" + checkInConfigDto.getRoomId()  + ":" + checkInConfigDto.getBedId()
                + ":" + checkInConfigDto.getFloorName()
                + ":" + checkInConfigDto.getCode());
        if (ObjectUtil.isNotEmpty(checkInConfig.getId())) {
            // 修改点：换床位时释放旧床位——原实现只占用新床位不释放旧床位，
            // 导致旧床位永远停留在"预定中(2)"状态，无法被其他老人使用。
            CheckInConfig oldConfig = checkInConfigMapper.selectByPrimaryKey(checkInConfig.getId());
            if (oldConfig != null && ObjectUtil.isNotEmpty(oldConfig.getBedNo())
                    && !oldConfig.getBedNo().equals(bedById.getBedNumber())) {
                Bed oldBed = bedMapper.getBedByNum(oldConfig.getBedNo());
                if (oldBed != null && oldBed.getBedStatus() != null && oldBed.getBedStatus() == 2) {
                    oldBed.setBedStatus(0);
                    bedMapper.updateBed(oldBed);
                }
            }
            //更新入住配置
            checkInConfigMapper.updateByPrimaryKeySelective(checkInConfig);

        } else {
            //新增入住配置
            checkInConfigMapper.insert(checkInConfig);
        }

        // 床位状态已在前面通过 tryOccupyBed 原子置为预定中(2)（本人重复提交时也已是 2），此处无需再更新

        //更新老人的床位数据
        Elder elder = elderMapper.selectByPrimaryKey(checkInConfig.getElderId());
        // 修改点：老人不存在时直接拦截，避免 NPE
        if (elder == null) {
            throw new BaseException("老人不存在");
        }
        elder.setBedId(bedById.getId());
        elder.setBedNumber(bedById.getBedNumber());
        elderMapper.updateByPrimaryKeySelective(elder);

        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(checkInConfigDto.getCheckInId());
        // 修改点：入住单不存在时直接拦截，避免 NPE
        if (checkIn == null) {
            throw new BaseException("入住单不存在");
        }
        //设置流程状态
        checkIn.setFlowStatus(CheckIn.FlowStatus.SIGN.getCode());
        //生成合同编号
        String ht = CodeUtil.generateCode("HT", redisTemplate, 5);
        checkIn.setRemark(ht);
        //更新入住时间
        checkIn.setCheckInTime(checkInConfig.getCheckInStartTime());
        checkInMapper.updateByPrimaryKeySelective(checkIn);
        //  操作记录
        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);

        //完成任务
        actFlowCommService.completeProcess("", checkInConfigDto.getTaskId(), user.getId().toString(), 1, null);

        //保存操作记录
        Long nextAssignee = actFlowCommService.getNextAssignee("checkIn", "checkIn:" + checkIn.getId());

        RecoreVo recoreVo = getRecoreVo(checkIn,
                user, AccraditationRecordConstant.AUDIT_STATUS_PASS,
                "同意", "养老顾问处理-入住配置",
                "法务处理-签约办理", nextAssignee
        ,AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        return 0;

    }

    /**
     * 获取操作记录数据
     * @param checkIn  入住对象
     * @param user  当前登录用户
     * @param status  审核状态
     * @param option  操作意见
     * @param step    当前步骤
     * @param nextStep   下一步说明
     * @param nextAssignee  下一个审核人
     * @return
     */
    private RecoreVo getRecoreVo(CheckIn checkIn, User user, Integer status, String option, String step, String nextStep, Long nextAssignee, Integer handleType) {
        return RecoreVoBuilder.buildRecoreVo(checkIn.getId(), AccraditationRecordConstant.RECORD_TYPE_CHECK_IN,
                checkIn.getFlowStatus(), user, status, option, step, nextStep, nextAssignee, handleType);
    }

    /**
     * 评估定级联动：写入/预建老人护理等级到入住配置。
     * <p>
     * 修改点：护理部组长完成入住评估后，依据评估结论自动定级，
     * 使养老顾问在入住配置步骤能直接带出护理等级，无需手动选择。
     * 若老人尚无入住配置（养老顾问尚未配置床位/费用），则预建一条最小配置，后续补全。
     * </p>
     *
     * @param elderId         老人id
     * @param nursingLevelId 护理等级id
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void applyNursingLevel(Long elderId, Long nursingLevelId) {
        if (ObjectUtil.isEmpty(elderId) || ObjectUtil.isEmpty(nursingLevelId)) {
            log.warn("评估定级联动跳过：参数缺失, elderId={}, nursingLevelId={}", elderId, nursingLevelId);
            return;
        }
        CheckInConfig exist = checkInConfigMapper.findCurrentConfigByElderId(elderId);
        if (ObjectUtil.isNotEmpty(exist)) {
            // 已存在配置：仅更新护理等级，保留其余字段（床位/费用等）
            exist.setNursingLevelId(nursingLevelId);
            checkInConfigMapper.updateByPrimaryKeySelective(exist);
        } else {
            // 预建最小配置：养老顾问后续补全床位、费用等信息
            CheckInConfig config = new CheckInConfig();
            config.setElderId(elderId);
            config.setNursingLevelId(nursingLevelId);
            checkInConfigMapper.insertSelective(config);
        }
    }
}

