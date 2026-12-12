package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.google.common.collect.Lists;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.*;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.BillMapper;
import com.itxinfei.eldercare.mapper.NursingElderMapper;
import com.itxinfei.eldercare.mapper.NursingTaskMapper;
import com.itxinfei.eldercare.mapper.UserMapper;
import com.itxinfei.eldercare.service.*;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.vo.NursingLevelVo;
import com.itxinfei.eldercare.vo.NursingPlanVo;
import com.itxinfei.eldercare.vo.NursingProjectPlanVo;
import com.itxinfei.eldercare.vo.NursingTaskVo;
import com.itxinfei.eldercare.vo.retreat.ElderVo;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class NursingTaskServiceImpl implements NursingTaskService {

    /**
     * 修改点：把散落在各处的护理任务状态魔法值抽为常量，
     * 便于状态机校验统一维护，避免 2/3 写反造成状态错乱。
     */
    /** 待执行 */
    private static final Integer NURSING_TASK_STATUS_PENDING = 1;
    /** 已执行 */
    private static final Integer NURSING_TASK_STATUS_DONE = 2;
    /** 已取消 */
    private static final Integer NURSING_TASK_STATUS_CANCELLED = 3;

    @Resource
    private NursingTaskMapper nursingTaskMapper;

    @Resource
    private CheckInConfigService checkInConfigService;

    @Resource
    private NursingLevelService nursingLevelService;

    @Resource
    private NursingPlanService nursingPlanService;

    @Autowired
    private UserMapper userMapper;

    @Resource
    private BillMapper billMapper;

    @Override
    public int insert(NursingTask record) {
        // 实现方法
        return nursingTaskMapper.insert(record);
    }

    @Override
    public NursingTaskVo selectByPrimaryKey(Long id) {
        // 实现方法
        NursingTask nursingTask = nursingTaskMapper.selectByPrimaryKey(id);
        // 修改点：原实现存在三处连环空指针（任务、入住配置、护理等级任一为空即 500）。
        // 护理等级名称属于展示性字段，缺失时降级为不展示，不应让详情接口整体失败。
        if (ObjectUtil.isEmpty(nursingTask)) {
            throw new BaseException("护理任务不存在");
        }
        CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(nursingTask.getElderId());
        if (ObjectUtil.isNotEmpty(checkInConfig) && ObjectUtil.isNotEmpty(checkInConfig.getNursingLevelId())) {
            NursingLevelVo byId = nursingLevelService.getById(checkInConfig.getNursingLevelId());
            if (ObjectUtil.isNotEmpty(byId)) {
                nursingTask.setLName(byId.getName());
            } else {
                log.warn("护理等级不存在，任务详情不展示等级名称, taskId={}, nursingLevelId={}",
                        id, checkInConfig.getNursingLevelId());
            }
        } else {
            log.warn("未找到有效入住配置，任务详情不展示护理等级, taskId={}, elderId={}", id, nursingTask.getElderId());
        }

        List<NursingElder> nursingElders = nursingElderMapper.selectByElderId(Lists.newArrayList(nursingTask.getElderId()));
        List<Long> collect = nursingElders.stream().map(NursingElder::getNursingId).collect(Collectors.toList());
        if (CollUtil.isNotEmpty(collect)) {
            List<User> users = userMapper.selectUserByIds(collect);
            nursingTask.setNursingName(users.stream().map(User::getRealName).collect(Collectors.toList()));
        }
        return BeanUtil.toBean(nursingTask, NursingTaskVo.class);
    }


    @Override
    public int batchInsert(List<NursingTask> list) {
        // 实现方法
        return nursingTaskMapper.batchInsert(list);
    }

    /**
     * 取消任务
     * @param taskId 任务ID
     */
    @Override
    public void cancelTask(Long taskId, String reason) {
        // 修改点1：补状态机校验。原实现无条件把任务改为「已取消」，
        // 已执行完成（status=2）或已取消（status=3）的任务会被再次取消，
        // 造成已完成服务被抹掉、护理记录与账单对不上。
        // 修改点2：删除末尾「查出来又不用」的无效查询。
        NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
        if (ObjectUtil.isEmpty(exist)) {
            throw new BaseException("护理任务不存在");
        }
        if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
            log.warn("护理任务状态不允许取消, taskId={}, status={}", taskId, exist.getStatus());
            throw new BaseException("该任务已执行或已取消，无法取消");
        }
        NursingTask nursingTask = new NursingTask();
        nursingTask.setId(taskId);
        nursingTask.setStatus(NURSING_TASK_STATUS_CANCELLED);
        nursingTask.setCancelReason(reason);
        nursingTaskMapper.updateByPrimaryKeySelective(nursingTask);
    }

    /**
     * 任务改期
     * @param taskId 任务ID
     * @param newTime 新的执行时间
     */
    @Override
    public void rescheduleTask(Long taskId, LocalDateTime newTime) {
        // 修改点：补状态机与参数校验。原实现可对已完成/已取消的任务改期，
        // 也允许把执行时间改到过去，产生「已过期却待执行」的脏任务。
        if (newTime == null) {
            throw new BaseException("请选择新的执行时间");
        }
        NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
        if (ObjectUtil.isEmpty(exist)) {
            throw new BaseException("护理任务不存在");
        }
        if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
            log.warn("护理任务状态不允许改期, taskId={}, status={}", taskId, exist.getStatus());
            throw new BaseException("该任务已执行或已取消，无法改期");
        }
        NursingTask nursingTask = new NursingTask();
        nursingTask.setId(taskId);
        nursingTask.setEstimatedServerTime(newTime);
        nursingTaskMapper.updateByPrimaryKeySelective(nursingTask);
    }

    /**
     * 任务执行
     * @param taskId 任务ID
     */
    @Override
    public void executeTask(Long taskId, LocalDateTime newTime, String image, String mark) {
        // 修改点1：补状态机校验，防止已完成任务被重复执行（重复护理记录、重复计件）
        //         以及已取消任务被"复活"为已完成。
        // 修改点2：删除末尾无效查询。
        NursingTask exist = nursingTaskMapper.selectByPrimaryKey(taskId);
        if (ObjectUtil.isEmpty(exist)) {
            throw new BaseException("护理任务不存在");
        }
        if (!NURSING_TASK_STATUS_PENDING.equals(exist.getStatus())) {
            log.warn("护理任务状态不允许执行, taskId={}, status={}", taskId, exist.getStatus());
            throw new BaseException("该任务已执行或已取消，无法重复执行");
        }
        NursingTask nursingTask = new NursingTask();
        nursingTask.setId(taskId);
        nursingTask.setStatus(NURSING_TASK_STATUS_DONE);
        nursingTask.setEstimatedServerTime(newTime);
        nursingTask.setTaskImage(image);
        nursingTask.setMark(mark);
        nursingTaskMapper.updateByPrimaryKeySelective(nursingTask);
    }


    @Autowired
    private NursingElderMapper nursingElderMapper;

    @Autowired
    private UserService userService;

    /**
     * 分页查询任务
     * @param page 页码
     * @param size 每页大小
     * @return 任务列表
     */
    @Override
    public PageResponse<NursingTaskVo> getTasksByPage(int page, int size, String elderName, Long nurseId, Long projectId, LocalDateTime startTime, LocalDateTime endTime, Integer status) {
        // 实现方法
        PageHelper.startPage(page, size);
        Page<NursingTask> nursingTasks = nursingTaskMapper.selectByParams(elderName, nurseId, projectId, startTime, endTime, status);
        return PageResponse.of(nursingTasks, NursingTaskVo.class);
    }

    

    /**
     * 生成护理任务
     * @param elderVo
     * @param signDate
     * @param startTime
     */
    @Override
    // 修改点：批量生成护理任务涉及多次读写，补充事务保证一致性
    @Transactional(rollbackFor = Exception.class)
    public void createMonthTask(ElderVo elderVo, LocalDateTime signDate, LocalDateTime startTime) {
        //获取老人的入住配置
        CheckInConfig checkInConfig = checkInConfigService.findCurrentConfigByElderId(elderVo.getId());
        // 修改点：以下各项缺失时原代码直接 NPE，改为告警后跳过，不阻断签约/账单主流程
        if (ObjectUtil.isEmpty(checkInConfig)) {
            log.warn("未找到入住配置，跳过护理任务生成, elderId={}", elderVo.getId());
            return;
        }
        if (ObjectUtil.isEmpty(startTime)) {
            startTime = checkInConfig.getCostStartTime();
        }
        if (ObjectUtil.isEmpty(startTime)) {
            log.warn("入住配置缺少费用开始时间，跳过护理任务生成, elderId={}", elderVo.getId());
            return;
        }
        //护理等级
        NursingLevelVo nursingLevelVo = nursingLevelService.getById(checkInConfig.getNursingLevelId());
        if (ObjectUtil.isEmpty(nursingLevelVo)) {
            log.warn("护理等级不存在，跳过护理任务生成, elderId={}, nursingLevelId={}",
                    elderVo.getId(), checkInConfig.getNursingLevelId());
            return;
        }
        //护理计划
        // 修改点：护理等级未配置关联计划(planId为空)时，提前告警退出，避免 NPE 静默失败
        if (ObjectUtil.isEmpty(nursingLevelVo.getPlanId())) {
            log.warn("护理等级未关联护理计划(planId为空)，跳过护理任务生成, elderId={}, nursingLevelId={}",
                    elderVo.getId(), checkInConfig.getNursingLevelId());
            return;
        }
        NursingPlanVo nursingPlanVo = nursingPlanService.getById(nursingLevelVo.getPlanId());
        if (ObjectUtil.isEmpty(nursingPlanVo) || CollUtil.isEmpty(nursingPlanVo.getProjectPlans())) {
            log.warn("护理计划为空，跳过护理任务生成, elderId={}, planId={}",
                    elderVo.getId(), nursingLevelVo.getPlanId());
            return;
        }

        String format = LocalDateTimeUtil.format(startTime, "yyyy-MM");
        //查询老人月度账单
        Bill bill = billMapper.selectByElderAndMonth(elderVo.getId(), format);
        if (ObjectUtil.isEmpty(bill)) {
            log.warn("未找到当月账单，跳过护理任务生成, elderId={}, billMonth={}", elderVo.getId(), format);
            return;
        }

        // 幂等校验：本次任务覆盖区间为 [startTime, 当月末]，若该老人在此区间已有任务，
        // 说明本月任务已生成过（XXL-Job 重试/补跑、或签约时已生成首月任务），直接跳过，避免重复任务。
        // 原实现无任何查重，BillJob 被重复调度时会 batchInsert 出重复护理任务。
        LocalDate rangeDate = startTime.toLocalDate();
        LocalDateTime rangeEnd = LocalDateTime.of(
                rangeDate.withDayOfMonth(rangeDate.lengthOfMonth()), LocalTime.of(23, 59, 59));
        if (nursingTaskMapper.countByElderAndTimeRange(elderVo.getId(), startTime, rangeEnd) > 0) {
            log.info("当月护理任务已生成，跳过重复生成, elderId={}, billMonth={}", elderVo.getId(), format);
            return;
        }

        //组装护理任务
        List<NursingTask> nursingTasks = new ArrayList<>();
        for (NursingProjectPlanVo v : nursingPlanVo.getProjectPlans()) {
            Integer executeFrequency = v.getExecuteFrequency();
            String executeTime = v.getExecuteTime();
            // 修改点：执行频次为空或非正数会导致除零异常；执行时间格式不合法会导致下标越界，统一跳过并告警
            if (executeFrequency == null || executeFrequency <= 0) {
                log.warn("护理项目执行频次非法，已跳过, projectId={}, executeFrequency={}", v.getProjectId(), executeFrequency);
                continue;
            }
            if (StringUtils.isEmpty(executeTime) || executeTime.length() < 5) {
                log.warn("护理项目执行时间格式非法，已跳过, projectId={}, executeTime={}", v.getProjectId(), executeTime);
                continue;
            }
            if (v.getExecuteCycle() == null) {
                log.warn("护理项目执行周期为空，已跳过, projectId={}", v.getProjectId());
                continue;
            }

            LocalDateTime firstExecutionTime = LocalDateTime.of(startTime.toLocalDate(), LocalTime.of(Integer.parseInt(executeTime.substring(0, 2)), Integer.parseInt(executeTime.substring(3, 5))));
            // 修改点：修正当月最后一天的计算。
            // 原实现 LocalDateTime.of(startTime.getYear(), checkInConfig.getCostStartTime().getMonth(),
            //                        startTime.toLocalDate().lengthOfMonth(), 23, 59)
            // 混用了三个来源：年份取 startTime、月份取 costStartTime、天数取 startTime 所在月的长度。
            // 当 startTime 与 costStartTime 不在同一个月时（如 8 月执行任务、费用起始为 2 月），
            // 会拼出 2 月 31 日这类非法日期直接抛 DateTimeException，导致整月护理任务生成失败；
            // 即使不抛异常也会算错任务区间。现统一以 startTime 所在自然月的最后一天为准。
            LocalDate startDate = startTime.toLocalDate();
            LocalDateTime monthEndTime = LocalDateTime.of(
                    startDate.withDayOfMonth(startDate.lengthOfMonth()), LocalTime.of(23, 59));
            long diffDays = monthEndTime.toLocalDate().toEpochDay() - startDate.toEpochDay() + 1;
            if (v.getExecuteCycle().equals(0)) {
                // 日
                createTaskByDay(firstExecutionTime, diffDays, nursingTasks, executeFrequency, bill, elderVo, signDate, v);
            } else if (v.getExecuteCycle().equals(1)) {
                // 周
                createTaskByWeek(firstExecutionTime, diffDays, nursingTasks, executeFrequency, bill, elderVo, signDate, v, monthEndTime);
            } else {
                // 月
                createTaskByMonth(firstExecutionTime, monthEndTime, nursingTasks, executeFrequency, bill, elderVo, signDate, v);
            }
        }

        if (CollUtil.isEmpty(nursingTasks)) {
            return;
        }
        nursingTaskMapper.batchInsert(nursingTasks);
    }

    private void createTaskByMonth(LocalDateTime firstExecutionTime, LocalDateTime monthEndTime, List<NursingTask> nursingTasks, Integer executeFrequency, Bill bill, ElderVo elderVo, LocalDateTime signDate, NursingProjectPlanVo v) {
        LocalDateTime executionTime = firstExecutionTime;
        // 修改点：monthEndTime 为当月最后一天 23:59，plusSeconds(1) 后仍在当月（23:59:01），
        // 原式取 getDayOfMonth() 得到的是「当月最后一天」，语义正确；此处仅补充负数保护，
        // 避免首次执行日晚于月末时得到负间隔，导致任务时间倒排到上个月。
        int span = monthEndTime.plusSeconds(1).getDayOfMonth() - executionTime.getDayOfMonth();
        Integer diffDay = span <= 0 ? 0 : span / executeFrequency;
        for (int x = 0; x < executeFrequency; x++) {
            LocalDateTime seconds = executionTime.plusDays(diffDay * x);
            NursingTask nursingTask = new NursingTask();
            nursingTask.setStatus(1);
            nursingTask.setTaskType((byte) 2);
            nursingTask.setRelNo(bill.getBillNo());
            nursingTask.setEstimatedServerTime(seconds);
            nursingTask.setCreateTime(signDate);
            nursingTask.setProjectId(v.getProjectId());
            nursingTask.setElderId(elderVo.getId());
            nursingTasks.add(nursingTask);
        }
    }

    /**
     * 修改点：计算「周频次」任务在一周内的执行间隔天数。
     * <p>
     * 使用 {@code toEpochDay()} 相减，避免原实现用 {@code getDayOfYear()} 相减
     * 在跨年时产生巨大负数（如 12/28 → 1/4 得到 -358）导致任务时间错乱。
     * 结果做非负保护，避免 0 频次或时间倒挂时产生负间隔。
     *
     * @param executionTime   本周首次执行时间
     * @param dayEndTime      本周结束时间
     * @param executeFrequency 每周执行次数
     * @return 每次执行之间相隔的天数，最小为 0
     */
    private long weekSpanDays(LocalDateTime executionTime, LocalDateTime dayEndTime, Integer executeFrequency) {
        long span = dayEndTime.toLocalDate().toEpochDay() - executionTime.toLocalDate().toEpochDay();
        if (span <= 0 || executeFrequency == null || executeFrequency <= 0) {
            return 0;
        }
        return span / executeFrequency;
    }

    private void createTaskByWeek(LocalDateTime firstExecutionTime, long diffDays, List<NursingTask> nursingTasks, Integer executeFrequency, Bill bill, ElderVo elderVo, LocalDateTime signDate, NursingProjectPlanVo v, LocalDateTime monthEndTime) {
        int i;
        for (i = 0; i < diffDays-7; i = i + 7) {
            LocalDateTime dayEndTime = LocalDateTime.of(firstExecutionTime.plusDays(i + 7).toLocalDate(), LocalTime.of(23, 59));
            LocalDateTime executionTime = firstExecutionTime.plusDays(i);
            // 修改点：改用 toEpochDay() 计算天数差。
            // 原式用 getDayOfYear() 相减，跨年时（如 12/28 → 1/4）会得到
            // 4 - 362 = -358 的巨大负数，任务时间被排到一年前，跨年月份护理任务全部错乱。
            long diffDay = weekSpanDays(executionTime, dayEndTime, executeFrequency);
            for (int x = 0; x < executeFrequency; x++) {
                LocalDateTime seconds = executionTime.plusDays(diffDay * x);
                NursingTask nursingTask = new NursingTask();
                nursingTask.setStatus(1);
                nursingTask.setTaskType((byte) 2);
                nursingTask.setRelNo(bill.getBillNo());
                nursingTask.setEstimatedServerTime(seconds);
                nursingTask.setCreateTime(signDate);
                nursingTask.setProjectId(v.getProjectId());
                nursingTask.setElderId(elderVo.getId());
                nursingTasks.add(nursingTask);
            }
        }

        // 修改点：原条件 i > diffDays-7 会漏掉「最后一段恰好等于 diffDays-7」的情况，
        // 导致当月最后不足一周的护理任务缺失。改为 >=。
        if (i >= diffDays-7 && i < diffDays) {
            LocalDateTime dayEndTime = LocalDateTime.of(firstExecutionTime.plusDays(i + 7).toLocalDate(), LocalTime.of(23, 59));
            LocalDateTime executionTime = firstExecutionTime.plusDays(i);
            // 修改点：同上，改用 toEpochDay() 避免跨年负数
            long diffDay = weekSpanDays(executionTime, dayEndTime, executeFrequency);
            for (int x = 0; x < executeFrequency; x++) {
                LocalDateTime seconds = executionTime.plusDays(diffDay * x);
                if (seconds.isAfter(monthEndTime)) {
                    break;
                }
                NursingTask nursingTask = new NursingTask();
                nursingTask.setStatus(1);
                nursingTask.setTaskType((byte) 2);
                nursingTask.setRelNo(bill.getBillNo());
                nursingTask.setEstimatedServerTime(seconds);
                nursingTask.setCreateTime(signDate);
                nursingTask.setProjectId(v.getProjectId());
                nursingTask.setElderId(elderVo.getId());
                nursingTasks.add(nursingTask);
            }
        }

    }

    private void createTaskByDay(LocalDateTime firstExecutionTime, long diffDays, List<NursingTask> nursingTasks, Integer executeFrequency, Bill bill, ElderVo elderVo, LocalDateTime signDate, NursingProjectPlanVo v) {
        for (int i = 0; i < diffDays; i++) {
            LocalDateTime executionTime = firstExecutionTime.plusDays(i);
            LocalDateTime dayEndTime = LocalDateTime.of(executionTime.toLocalDate(), LocalTime.of(23, 59));
            // 修改点：修正「日频次」任务的时间间隔计算。
            // 原式 (dayEndTime.plusSeconds(1).getHour() - executionTime.getHour()) / executeFrequency
            // 中 23:59 + 1 秒 = 次日 00:00，getHour() 恒为 0，
            // 于是 diffHour = (0 - 执行小时)/频次 恒为「负数」，
            // 导致同一天内的多次护理任务被排到执行时间之前（越排越早，甚至排到前一天），
            // 日频次护理任务时间全部错乱。
            // 现改为用「当天剩余小时数」均分：从首次执行时间到当日 24:00 之间平均分布。
            long remainHours = Duration.between(executionTime, dayEndTime.plusMinutes(1)).toHours();
            long diffHour = remainHours <= 0 ? 0 : remainHours / executeFrequency;
            for (int x = 0; x < executeFrequency; x++) {
                LocalDateTime seconds = executionTime.plusHours(diffHour * x);
                NursingTask nursingTask = new NursingTask();
                nursingTask.setStatus(1);
                nursingTask.setTaskType((byte) 2);
                nursingTask.setRelNo(bill.getBillNo());
                nursingTask.setEstimatedServerTime(seconds);
                nursingTask.setCreateTime(signDate);
                nursingTask.setProjectId(v.getProjectId());
                nursingTask.setElderId(elderVo.getId());
                nursingTasks.add(nursingTask);
            }
        }
    }
}
