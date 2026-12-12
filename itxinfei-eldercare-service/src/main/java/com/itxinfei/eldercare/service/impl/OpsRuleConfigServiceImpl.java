package com.itxinfei.eldercare.service.impl;

import cn.hutool.json.JSONUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.OpsRuleConfigDto;
import com.itxinfei.eldercare.entity.OpsRuleConfig;
import com.itxinfei.eldercare.entity.OpsRuleConfigLog;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.OpsRuleConfigLogMapper;
import com.itxinfei.eldercare.mapper.OpsRuleConfigMapper;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.OpsRuleConfigVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 运营规则配置 ServiceImpl（14.5.112 / 14.5.113）
 * 即时生效：写后清 Redis；变更同事务写审计（FR-3.21.05）。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class OpsRuleConfigServiceImpl implements OpsRuleConfigService {

    /** 缓存前缀（对齐 Constants 风格） */
    private static final String CACHE_PREFIX = "ops:rule:";

    /** 高风险规则：变更原因必填（清单待业务确认，可配置化） */
    private static final Set<String> HIGH_RISK = Set.of(
            "bill.prorate.bed", "bill.overdue.days", "refund.max.count", "bill.data.scope");

    @Resource
    private OpsRuleConfigMapper configMapper;
    @Resource
    private OpsRuleConfigLogMapper logMapper;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    public List<OpsRuleConfig> selectList(OpsRuleConfig query) {
        return configMapper.selectList(query);
    }

    @Override
    public PageResponse<OpsRuleConfigVo> pageList(OpsRuleConfig query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<OpsRuleConfig> page = configMapper.selectPage(query);
        return PageResponse.of(page, OpsRuleConfigVo.class);
    }

    @Override
    public OpsRuleConfigVo getById(Long id) {
        OpsRuleConfig entity = configMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("规则不存在");
        }
        OpsRuleConfigVo vo = new OpsRuleConfigVo();
        vo.setId(entity.getId());
        vo.setRuleCode(entity.getRuleCode());
        vo.setRuleName(entity.getRuleName());
        vo.setRuleType(entity.getRuleType());
        vo.setRuleValue(entity.getRuleValue());
        vo.setEffectiveScope(entity.getEffectiveScope());
        vo.setStatus(entity.getStatus());
        vo.setVersion(entity.getVersion());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    @Override
    public String getValue(String ruleCode) {
        String key = CACHE_PREFIX + ruleCode;
        Object cached = redisTemplate.opsForValue().get(key);
        if (cached != null) {
            return (String) cached;
        }
        OpsRuleConfig entity = configMapper.selectByCode(ruleCode);
        if (entity == null || !"0".equals(entity.getStatus())) {
            return null;
        }
        redisTemplate.opsForValue().set(key, entity.getRuleValue(), 10, TimeUnit.MINUTES);
        return entity.getRuleValue();
    }

    @Override
    public int getInt(String ruleCode, String field, int defaultValue) {
        String value = getValue(ruleCode);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            Integer parsed = JSONUtil.parseObj(value).getInt(field);
            return parsed == null ? defaultValue : parsed;
        } catch (Exception e) {
            log.warn("解析规则值失败，使用默认值：ruleCode={}, field={}, value={}", ruleCode, field, value, e);
            return defaultValue;
        }
    }

    @Override
    public String getString(String ruleCode, String field, String defaultValue) {
        String value = getValue(ruleCode);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            String parsed = JSONUtil.parseObj(value).getStr(field);
            return parsed == null ? defaultValue : parsed;
        } catch (Exception e) {
            log.warn("解析规则值失败，使用默认值：ruleCode={}, field={}, value={}", ruleCode, field, value, e);
            return defaultValue;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(OpsRuleConfigDto dto) {
        if (configMapper.selectByCode(dto.getRuleCode()) != null) {
            throw new BaseException("规则键已存在：" + dto.getRuleCode());
        }
        OpsRuleConfig entity = new OpsRuleConfig();
        entity.setRuleCode(dto.getRuleCode());
        entity.setRuleName(dto.getRuleName());
        entity.setRuleType(dto.getRuleType());
        entity.setRuleValue(dto.getRuleValue());
        entity.setEffectiveScope(dto.getEffectiveScope());
        entity.setStatus(dto.getStatus());
        entity.setVersion(1);
        entity.setCreateBy(UserThreadLocal.getUserId());
        entity.setUpdateBy(UserThreadLocal.getUserId());
        configMapper.insert(entity);

        writeLog(entity.getId(), entity, null, entity.getRuleValue(), dto.getReason());
        redisTemplate.delete(CACHE_PREFIX + dto.getRuleCode());
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(OpsRuleConfigDto dto) {
        if (dto.getId() == null) {
            throw new BaseException("规则id不能为空");
        }
        OpsRuleConfig old = configMapper.selectById(dto.getId());
        if (old == null) {
            throw new BaseException("规则不存在");
        }
        if (HIGH_RISK.contains(dto.getRuleCode()) && isBlank(dto.getReason())) {
            throw new BaseException("高风险规则必须填写变更原因");
        }
        OpsRuleConfig entity = new OpsRuleConfig();
        entity.setId(dto.getId());
        entity.setRuleCode(dto.getRuleCode());
        entity.setRuleName(dto.getRuleName());
        entity.setRuleType(dto.getRuleType());
        entity.setRuleValue(dto.getRuleValue());
        entity.setEffectiveScope(dto.getEffectiveScope());
        entity.setStatus(dto.getStatus());
        entity.setUpdateBy(UserThreadLocal.getUserId());
        configMapper.updateById(entity);

        writeLog(old.getId(), old, old.getRuleValue(), dto.getRuleValue(), dto.getReason());
        redisTemplate.delete(CACHE_PREFIX + dto.getRuleCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的规则");
        }
        for (Long id : ids) {
            OpsRuleConfig old = configMapper.selectById(id);
            if (old != null) {
                writeLog(old.getId(), old, old.getRuleValue(), null, "删除配置");
                redisTemplate.delete(CACHE_PREFIX + old.getRuleCode());
            }
        }
        configMapper.deleteByIds(ids);
    }

    @Override
    public List<OpsRuleConfigLog> history(String ruleCode) {
        return logMapper.selectByRuleCode(ruleCode);
    }

    @Override
    public PageResponse<OpsRuleConfigLog> logPage(OpsRuleConfigLog query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<OpsRuleConfigLog> page = logMapper.selectPage(query);
        return PageResponse.of(page, OpsRuleConfigLog.class);
    }

    private void writeLog(Long ruleId, OpsRuleConfig rule, String before, String after, String reason) {
        OpsRuleConfigLog entity = new OpsRuleConfigLog();
        entity.setRuleId(ruleId);
        entity.setRuleCode(rule.getRuleCode());
        entity.setRuleType(rule.getRuleType());
        entity.setBeforeValue(before);
        entity.setAfterValue(after);
        entity.setEffectiveScope(rule.getEffectiveScope());
        entity.setReason(reason);
        entity.setOperator(UserThreadLocal.getSubject());
        entity.setOperateTime(LocalDateTime.now());
        logMapper.insert(entity);
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
