
package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.google.common.collect.Lists;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.ElderDto;
import com.itxinfei.eldercare.dto.NursingElderDto;
import com.itxinfei.eldercare.entity.Elder;
import com.itxinfei.eldercare.entity.NursingElder;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.ElderMapper;
import com.itxinfei.eldercare.mapper.NursingElderMapper;
import com.itxinfei.eldercare.service.ElderService;
import com.itxinfei.eldercare.utils.ObjectUtil;
import com.itxinfei.eldercare.vo.ChoiceElderVo;
import com.itxinfei.eldercare.vo.retreat.ElderVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * ElderServiceImpl是ElderService的实现类
 */
@Service
public class ElderServiceImpl implements ElderService {

    @Autowired
    private ElderMapper elderMapper;

    @Resource
    private NursingElderMapper nursingElderMapper;

    /**
     * 根据id删除老人信息
     * 修改点：原实现物理删除无任何校验，在住老人被删后账单/合同/护理任务全部孤儿（资损）。
     * 现改为：① 在住（status=1）老人禁止删除；② 有护理关联禁止删除；③ 逻辑删（status=0）保留数据供追溯。
     */
    @Override
    public int deleteByPrimaryKey(Long id) {
        Elder elder = elderMapper.selectByPrimaryKey(id);
        if (elder == null) {
            return 0;
        }
        if (Integer.valueOf(1).equals(elder.getStatus())) {
            throw new BaseException("老人在住中，不可删除，请先办理退住");
        }
        List<NursingElder> nursingElders = nursingElderMapper.selectByElderId(Lists.newArrayList(id));
        if (nursingElders != null && !nursingElders.isEmpty()) {
            throw new BaseException("老人存在护理关联，不可删除，请先解除护理关系");
        }
        Elder update = new Elder();
        update.setId(id);
        update.setStatus(0);
        return elderMapper.updateByPrimaryKeySelective(update);
    }

    /**
     * 插入老人信息
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Elder insert(ElderDto elderDto) {
        Elder elder = BeanUtil.toBean(elderDto, Elder.class);
        elder.setStatus(4);
        elder.setRemark("0");
        ElderVo elderVo = selectByIdCardAndName(elderDto.getIdCardNo(), elderDto.getName());
        if (ObjectUtil.isNotEmpty(elderVo)) {
            // 修改点：同名同身份证已存在且未删除（status!=0）时拒绝重复建档——
            // 原实现给新记录名字加后缀（张三1/张三2）导致一人多档案、账单归属混乱。
            if (!Integer.valueOf(0).equals(elderVo.getStatus())) {
                throw new BaseException("该身份证号已存在老人档案：" + elderDto.getName());
            }
            // 已删除的档案可重建，复用原 remark 计数逻辑
            int i = Integer.parseInt(elderVo.getRemark() == null ? "0" : elderVo.getRemark()) + 1;
            elder.setName(elder.getName() + i);
            elderVo.setRemark(i + "");
            Elder elder1 = BeanUtil.toBean(elderVo, Elder.class);
            elderMapper.updateByPrimaryKeySelective(elder1);
        }
        elderMapper.insert(elder);
        return elder;
    }

    /**
     * 选择性插入老人信息
     */
    @Override
    public int insertSelective(ElderDto elderDto) {
        Elder elder = BeanUtil.toBean(elderDto, Elder.class);
        return elderMapper.insertSelective(elder);
    }

    /**
     * 根据id选择老人信息
     */
    @Override
    public ElderVo selectByPrimaryKey(Long id) {
        Elder elder = elderMapper.selectByPrimaryKey(id);
        // 修改点：老人不存在时返回 null，避免 NPE
        if (elder == null) {
            return null;
        }
        return BeanUtil.toBean(elder, ElderVo.class);
    }

    /**
     * 选择性更新老人信息
     */
    @Override
    public Elder updateByPrimaryKeySelective(ElderDto elderDto, boolean b) {
        Elder elder = BeanUtil.toBean(elderDto, Elder.class);
        if (b) {
            elder.setRemark("0");
            ElderVo elderVo = selectByIdCardAndName(elderDto.getIdCardNo(), elderDto.getName());
            if (ObjectUtil.isNotEmpty(elderVo)) {
                int i = Integer.parseInt(elderVo.getRemark()) + 1;
                elder.setName(elder.getName() + i);
                elderVo.setRemark(i + "");
                Elder elder1 = BeanUtil.toBean(elderVo, Elder.class);
                elderMapper.updateByPrimaryKeySelective(elder1);
                return elder1;
            }
        }
        elderMapper.updateByPrimaryKeySelective(elder);
        return elder;
    }

    /**
     * 更新老人信息
     */
    @Override
    public int updateByPrimaryKey(ElderDto elderDto) {
        Elder elder = BeanUtil.toBean(elderDto, Elder.class);
        return elderMapper.updateByPrimaryKey(elder);
    }


    /**
     * 根据身份证号和姓名查询老人信息
     */
    @Override
    public ElderVo selectByIdCardAndName(String idCard, String name) {
        Elder elder = elderMapper.selectByIdCardAndName(idCard, name);
        // 修改点：老人不存在时返回 null，避免 NPE
        if (elder == null) {
            return null;
        }
        return BeanUtil.toBean(elder, ElderVo.class);
    }


    /**
     * 根据身份证号和姓名查询老人信息
     */
    @Override
    public List<ElderVo> selectList() {
        List<Elder> elder = elderMapper.selectList();
        return BeanUtil.copyToList(elder, ElderVo.class);
    }

    /**
     * 分页游标查询在住老人（月度任务专用）。
     * 修改点：P2 性能优化——原 BillJob 通过 selectList() 一次性全表载入所有在住老人，
     * 老人量级大时内存峰值高且单线程阻塞；现改为 PageHelper 分页游标，由调用方控制批次。
     */
    @Override
    public List<ElderVo> selectListForJob(int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<Elder> elder = elderMapper.selectListForJob();
        return BeanUtil.copyToList(elder, ElderVo.class);
    }

    @Override
    public List<Elder> selectByIds(List<Long> ids) {
        return elderMapper.selectByIds(ids);
    }

    /**
     * 选择老人列表
     *
     * @param name     老人姓名
     * @param idCardNo 身份证号
     * @param pageNum
     * @param pageSize
     * @return
     */
    @Override
    public PageResponse selectListByPage(String name, String idCardNo, Integer pageNum, Integer pageSize) {
        // 使用pagehelper进行分页查询护理等级数据
        PageHelper.startPage(pageNum, pageSize);
        Page<ChoiceElderVo> page = elderMapper.selectListByPage(name, idCardNo, pageNum, pageSize);
        // 封装分页信息
        return PageResponse.of(page, ChoiceElderVo.class);
    }

    // 修改点：加 @Transactional——原实现先 delete 后 batchInsert 无事务，
    // 插入失败时护理关系被静默删除（数据丢失）。
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setNursing(List<NursingElderDto> nursingElders) {
        List<NursingElder> nursingElderList = new ArrayList<>();
        nursingElders.forEach(v -> {
            v.getNursingIds().forEach(v1 -> {
                NursingElder nursingElder = BeanUtil.toBean(v, NursingElder.class);
                nursingElder.setNursingId(v1);
                nursingElderList.add(nursingElder);
            });
        });
        nursingElderMapper.deleteByElderIds(nursingElders.stream().map(NursingElderDto::getElderId).collect(Collectors.toList()).toArray(Long[]::new));
        nursingElderMapper.batchInsert(nursingElderList);
    }


    /**
     * 根据身份证号和姓名查询老人信息
     */
    @Override
    public ElderVo selectByIdCard(String idCard, String name) {
        Elder elder = elderMapper.selectByIdCardAndName(idCard, name);
        // 修改点：老人不存在时返回 null，避免 NPE
        if (elder == null) {
            return null;
        }
        return BeanUtil.toBean(elder, ElderVo.class);
    }

    @Override
    public ElderVo selectByIdCard(String idCard) {
        Elder elder = elderMapper.selectByIdCard(idCard);
        // 修改点：老人不存在时返回 null，避免 NPE
        if (elder == null) {
            return null;
        }
        return BeanUtil.toBean(elder, ElderVo.class);
    }

    /**
     * 清除老人床位编号
     * @param elderId
     */
    @Override
    public void clearBedNum(Long elderId) {
        elderMapper.clearBedNum(elderId);
    }
}


