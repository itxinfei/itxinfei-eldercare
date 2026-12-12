package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import com.alibaba.fastjson.JSON;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.constant.AccraditationRecordConstant;
import com.itxinfei.eldercare.dto.BedDto;
import com.itxinfei.eldercare.dto.BillDto;
import com.itxinfei.eldercare.dto.ContractDto;
import com.itxinfei.eldercare.dto.ElderDto;
import com.itxinfei.eldercare.entity.*;
import com.itxinfei.eldercare.enums.ContractStatusEnum;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.BalanceMapper;
import com.itxinfei.eldercare.mapper.BedMapper;
import com.itxinfei.eldercare.mapper.CheckInMapper;
import com.itxinfei.eldercare.mapper.ContractMapper;
import com.itxinfei.eldercare.service.*;
import com.itxinfei.eldercare.utils.RecoreVoBuilder;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.ContractVo;
import com.itxinfei.eldercare.vo.RecoreVo;
import com.itxinfei.eldercare.vo.retreat.ElderVo;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 合同 Service 实现类
 */
@Service
public class ContractServiceImpl implements ContractService {

    @Autowired
    private ContractMapper contractMapper;

    @Resource
    private MemberService memberService;

    @Autowired
    private ActFlowCommService actFlowCommService;

    @Autowired
    private CheckInMapper checkInMapper;

    @Autowired
    private AccraditationRecordService accraditationRecordService;

    @Resource
    private ElderService elderService;

    @Resource
    private NursingTaskService nursingTaskService;

    @Resource
    private BillService billService;

    @Resource
    private CheckInConfigService checkInConfigService;

    @Resource
    private BedService bedService;

    @Resource
    private BalanceMapper balanceMapper;

    @Resource
    private BedMapper bedMapper;

    /**
     * 根据id查询合同
     * @param id 合同id
     * @return 合同实体类
     */
    @Override
    public ContractVo getById(Long id) {
        Contract contract = contractMapper.selectByPrimaryKey(id);
        if (ObjectUtil.isEmpty(contract)) {
            throw new BaseException("合同不存在");
        }
        return BeanUtil.toBean(contract, ContractVo.class);
    }

    /**
     * 添加合同
     * @param contractDto 合同dto
     * @return 添加结果
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public int sign(ContractDto contractDto) {
        Contract contract = new Contract();
        BeanUtils.copyProperties(contractDto, contract);

        // 流程状态 操作记录
        CheckIn checkIn = checkInMapper.selectByPrimaryKey(contractDto.getCheckInId());
        // 修改点：入住单不存在时直接拦截，避免后续 NPE
        if (ObjectUtil.isEmpty(checkIn)) {
            throw new BaseException("入住申请不存在，checkInId=" + contractDto.getCheckInId());
        }
        if (CheckIn.Status.FINISHED.getCode().equals(checkIn.getStatus())) {
            throw new BaseException("该老人已经完成入住办理");
        }
        // 修改点：加 CLOSED 状态校验——已关闭（被驳回/撤销）的入住单不可签约，
        // 防止 CLOSED → FINISHED 非法状态跳变
        if (CheckIn.Status.CLOSED.getCode().equals(checkIn.getStatus())) {
            throw new BaseException("该入住申请已关闭，不可签约");
        }
        //设置流程状态
        checkIn.setStatus(CheckIn.Status.FINISHED.getCode());
        checkInMapper.updateByPrimaryKeySelective(checkIn);

        //  操作记录
        //从当前线程中获取用户数据
        String subject = UserThreadLocal.getSubject();
        User user = JSON.parseObject(subject, User.class);


        CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(checkIn.getElderId());
        // 修改点：入住配置缺失时无法确定床位与押金，直接拦截而非 NPE
        if (ObjectUtil.isEmpty(checkInConfig)) {
            throw new BaseException("未找到该老人的入住配置，无法签约");
        }
        // 老人
        ElderDto elderDto = new ElderDto();
        elderDto.setId(checkInConfig.getElderId());
        elderDto.setStatus(1);
        elderService.updateByPrimaryKeySelective(elderDto, false);

        // 余额
        // 修改点：原实现"先删后插"会把老人已有的预交款/欠费直接清零。
        // 现改为：已存在余额记录时只更新押金，不存在时才新建。
        Balance existBalance = balanceMapper.selectByElderId(elderDto.getId());
        if (ObjectUtil.isNotEmpty(existBalance)) {
            existBalance.setDepositAmount(checkInConfig.getDepositAmount());
            existBalance.setStatus(0);
            balanceMapper.updateByPrimaryKeySelective(existBalance);
        } else {
            Balance balance = new Balance();
            balance.setElderId(elderDto.getId());
            balance.setPrepaidBalance(BigDecimal.ZERO);
            balance.setArrearsAmount(BigDecimal.ZERO);
            balance.setStatus(0);
            balance.setDepositAmount(checkInConfig.getDepositAmount());
            balanceMapper.insert(balance);
        }

        // 床位状态
        Bed bedByNum = bedMapper.getBedByNum(checkInConfig.getBedNo());
        // 修改点：床位不存在时拦截，避免 BeanUtil 转换出空对象后更新失败且无提示
        if (ObjectUtil.isEmpty(bedByNum)) {
            throw new BaseException("床位不存在，bedNo=" + checkInConfig.getBedNo());
        }
        BedDto bedDto = BeanUtil.toBean(bedByNum, BedDto.class);
        bedDto.setBedStatus(1);
        bedService.updateBed(bedDto);


        ElderVo elderVo = elderService.selectByPrimaryKey(checkIn.getElderId());
        if (ObjectUtil.isEmpty(elderVo)) {
            throw new BaseException("老人信息不存在，elderId=" + checkIn.getElderId());
        }

        contract.setElderName(elderVo.getName());
        contract.setElderId(checkIn.getElderId());
        contract.setCheckInNo(checkIn.getCheckInCode());
        contract.setStatus(ContractStatusEnum.PENDING_EFFECTIVE.getOrdinal());

        // 修改点：合同先落库再做账单/护理任务/流程流转。
        // 原实现把 insert 放在方法最后，一旦后续步骤抛异常，日志与外部调用会看到"已签约"的假象。
        int rows = contractMapper.insert(contract);

        // 生成首月账单
        BillDto billDto = new BillDto();
        billDto.setElderId(elderVo.getId());
        String format = LocalDateTimeUtil.format(checkInConfig.getCostStartTime(), "yyyy-MM");
        billDto.setBillMonth(format);
        billService.createMonthBill(billDto);
        // 生成护理任务 创建时间是签约时间
        nursingTaskService.createMonthTask(elderVo, contract.getSignDate(), null);
        actFlowCommService.completeProcess("", contractDto.getTaskId(), user.getId().toString(), 1, CheckIn.Status.FINISHED.getCode());


        RecoreVo recoreVo = getRecoreVo(
                checkIn,
                user,
                AccraditationRecordConstant.AUDIT_STATUS_PASS,
                "同意",
                "法务处理-签约办理",
                "",
                null,
                AccraditationRecordConstant.RECORD_HANDLE_TYPE_PROCESSED);
        accraditationRecordService.insert(recoreVo);

        return rows;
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
     * 更新合同
     * @param contractDto 合同dto
     * @return 更新结果
     */
    @Override
    public int update(ContractDto contractDto) {
        Contract contract = new Contract();
        BeanUtils.copyProperties(contractDto, contract);
        return contractMapper.updateByPrimaryKey(contract);
    }

    /**
     * 根据id删除合同
     * @param id 合同id
     * @return 删除结果
     */
    @Override
    public int deleteById(Long id) {
        return contractMapper.deleteByPrimaryKey(id);
    }

    /**
     * 分页查询合同信息
     *
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @param contractNo 合同编号
     * @param elderName 老人姓名
     * @param status 合同状态
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 分页结果
     */
    @Override
    public PageResponse<ContractVo> selectByPage(Integer pageNum, Integer pageSize, String contractNo, String elderName,
                                                 Integer status, LocalDateTime startTime, LocalDateTime endTime) {
        // 通过丙方手机号关联合同
        String phone = null;
        Long userId = UserThreadLocal.getUserId();
        if (ObjectUtil.isNotEmpty(userId)) {
            Member byId = memberService.getById(userId);
            if (ObjectUtil.isNotEmpty(byId)) {
                phone = byId.getPhone();
            }
        }
        // 修改点：PageHelper.startPage 移到最后一次 DB 查询（contractMapper.selectByPage）之前——
        // 原实现在方法开头 startPage，随后 memberService.getById 的查询会消耗分页参数，
        // 导致 selectByPage 实际不分页、返回全量数据。
        PageHelper.startPage(pageNum, pageSize);
        Page<Contract> page = contractMapper.selectByPage(phone, contractNo, elderName, status, startTime, endTime);
        return PageResponse.of(page, ContractVo.class);
    }

    @Override
    public List<Contract> listAllContracts() {
        return contractMapper.listAllContracts();
    }

    @Override
    public void updateBatchById(List<Contract> updateList) {
        // 修改点：原实现把整批合同统一更新为 updateList.get(0).getStatus()，
        // 一旦调用方传入不同状态的合同会批量错乱。改为逐条按其自身状态更新，杜绝状态覆盖风险
        if (updateList == null || updateList.isEmpty()) {
            return;
        }
        updateList.forEach(contractMapper::updateByPrimaryKeySelective);
    }

    @Override
    public List<ContractVo> listByMemberPhone(String phone) {
        return contractMapper.listByMemberPhone(phone);
    }
}


