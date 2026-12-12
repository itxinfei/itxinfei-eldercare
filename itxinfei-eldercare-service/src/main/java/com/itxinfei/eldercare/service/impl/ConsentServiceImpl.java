package com.itxinfei.eldercare.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.ConsentGrantDto;
import com.itxinfei.eldercare.entity.ConsentAudit;
import com.itxinfei.eldercare.entity.ConsentRecord;
import com.itxinfei.eldercare.enums.ConsentPurpose;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.ConsentAuditMapper;
import com.itxinfei.eldercare.mapper.ConsentRecordMapper;
import com.itxinfei.eldercare.mapper.DeviceMapper;
import com.itxinfei.eldercare.security.ElderOwnershipGuard;
import com.itxinfei.eldercare.service.ConsentService;
import com.itxinfei.eldercare.service.OpsRuleConfigService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 健康数据单独同意 ServiceImpl（14.5.106 / FR-3.28.01）。
 *
 * <p>口径：v1.1-48 F15-REC 推荐值（待法务拍板，非法律意见）：
 * <ul>
 *   <li>主体：家属端登录视为 family（须已绑定老人）；管理端视为 admin（代操作留痕）；</li>
 *   <li>幂等键「主体 + 老人 + 用途」唯一，乐观锁版本号；留痕与状态变更同事务；</li>
 *   <li>查询侧 / 采集侧均拦，实时生效（撤回即清缓存）；开关走运营规则，默认开启；</li>
 *   <li>缓存 TTL ≤ 10 分钟。</li>
 * </ul>
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class ConsentServiceImpl implements ConsentService {

    /** 授权状态缓存 key 前缀（consent:{elderId}:{purpose}） */
    private static final String CACHE_PREFIX = "consent:";

    /** 缓存 TTL（分钟），满足 Q-214「TTL ≤ 10 分钟」 */
    private static final long CACHE_TTL_MINUTES = 10L;

    /** 查询侧拦截开关规则键（运营规则可改） */
    private static final String RULE_QUERY_ENFORCE = "consent.query.enforce";

    /** 采集侧拦截开关规则键（运营规则可改） */
    private static final String RULE_COLLECT_ENFORCE = "consent.collect.enforce";

    /** 主体类型：家属（C 端登录会员） */
    private static final String SUBJECT_FAMILY = "family";

    /** 主体类型：管理端代操作 */
    private static final String SUBJECT_ADMIN = "admin";

    /** 状态：已同意 */
    private static final int STATUS_GRANTED = 1;

    /** 状态：已撤回 */
    private static final int STATUS_WITHDRAWN = 2;

    @Resource
    private ConsentRecordMapper consentRecordMapper;

    @Resource
    private ConsentAuditMapper consentAuditMapper;

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private ElderOwnershipGuard elderOwnershipGuard;

    @Resource
    private OpsRuleConfigService opsRuleConfigService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 是否允许管理端代操作（默认允许，后台可改）。
     * 关闭后管理端仅能查询授权记录，不能代为授权 / 撤回。
     */
    @Value("${itxinfei-eldercare.consent.admin-proxy-enabled:true}")
    private boolean adminProxyEnabled;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void grant(ConsentGrantDto dto) {
        assertElderId(dto.getElderId());
        Subject subject = resolveSubject(dto.getElderId());
        ConsentPurpose purpose = ConsentPurpose.of(dto.getPurpose());
        String version = StrUtil.isBlank(dto.getConsentVersion())
                ? purpose.getDefaultVersion() : dto.getConsentVersion().trim();

        ConsentRecord record = consentRecordMapper.selectByKey(
                subject.type, subject.id, dto.getElderId(), purpose.name());
        if (record != null && record.getStatus() != null && record.getStatus() == STATUS_GRANTED) {
            // 幂等：已同意不重复授权、不重复留痕
            return;
        }

        String dataScope = purpose.getDefaultDataScope();
        String contentHash = hash(version, dataScope, dto.getElderId());
        LocalDateTime now = LocalDateTime.now();

        if (record == null) {
            ConsentRecord entity = new ConsentRecord();
            entity.setSubjectType(subject.type);
            entity.setSubjectId(subject.id);
            entity.setElderId(dto.getElderId());
            entity.setPurpose(purpose.name());
            entity.setDataScope(dataScope);
            entity.setConsentVersion(version);
            entity.setStatus(STATUS_GRANTED);
            entity.setGrantTime(now);
            entity.setContentHash(contentHash);
            entity.setCreateBy(UserThreadLocal.getUserId());
            entity.setUpdateBy(entity.getCreateBy());
            consentRecordMapper.insert(entity);
            writeAudit(entity.getId(), "grant", subject, dto.getReason(), null, STATUS_GRANTED);
        } else {
            // 重新授权（已撤回 / 已过期）：新版本授权书重新勾选，不默认继承（Q-213）
            int rows = consentRecordMapper.updateState(record.getId(), record.getVersion(), STATUS_GRANTED,
                    version, dataScope, contentHash, now, null, UserThreadLocal.getUserId());
            if (rows == 0) {
                throw new BaseException("授权状态已变更，请刷新后重试");
            }
            writeAudit(record.getId(), "re_grant", subject, dto.getReason(),
                    record.getStatus(), STATUS_GRANTED);
        }
        evictCache(dto.getElderId(), purpose.name());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(ConsentGrantDto dto) {
        assertElderId(dto.getElderId());
        Subject subject = resolveSubject(dto.getElderId());
        ConsentPurpose purpose = ConsentPurpose.of(dto.getPurpose());

        ConsentRecord record = consentRecordMapper.selectByKey(
                subject.type, subject.id, dto.getElderId(), purpose.name());
        if (record == null || record.getStatus() == null || record.getStatus() != STATUS_GRANTED) {
            // 幂等：无授权记录或已撤回 / 已过期，不产生第二条状态迁移
            return;
        }

        int rows = consentRecordMapper.updateState(record.getId(), record.getVersion(), STATUS_WITHDRAWN,
                record.getConsentVersion(), record.getDataScope(), record.getContentHash(),
                record.getGrantTime(), LocalDateTime.now(), UserThreadLocal.getUserId());
        if (rows == 0) {
            throw new BaseException("授权状态已变更，请刷新后重试");
        }
        writeAudit(record.getId(), "withdraw", subject, dto.getReason(), STATUS_GRANTED, STATUS_WITHDRAWN);
        evictCache(dto.getElderId(), purpose.name());
    }

    @Override
    public List<ConsentRecord> listByElder(Long elderId, String purpose) {
        ConsentRecord query = new ConsentRecord();
        query.setElderId(elderId);
        query.setPurpose(StrUtil.isBlank(purpose) ? null : purpose);
        return consentRecordMapper.selectPage(query);
    }

    @Override
    public List<ConsentRecord> listAccessible(Long elderId, String purpose) {
        // 家属端只能看自己绑定老人的授权记录；管理端不限
        if (UserThreadLocal.getUserId() != null) {
            elderOwnershipGuard.assertOwns(elderId);
        }
        return listByElder(elderId, purpose);
    }

    @Override
    public PageResponse<ConsentRecord> page(ConsentRecord query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<ConsentRecord> page = consentRecordMapper.selectPage(query);
        return PageResponse.of(page, ConsentRecord.class);
    }

    @Override
    public List<ConsentAudit> history(Long consentId) {
        return consentAuditMapper.selectByConsentId(consentId);
    }

    @Override
    public boolean isPurposeGranted(Long elderId, String purpose) {
        if (!isEnforceEnabled(RULE_QUERY_ENFORCE)) {
            return true;
        }
        String key = cacheKey(elderId, purpose);
        Object cached = stringRedisTemplate.opsForValue().get(key);
        if (cached != null) {
            return STATUS_GRANTED == Integer.parseInt(String.valueOf(cached));
        }
        boolean granted = consentRecordMapper.countValid(elderId, purpose) > 0;
        stringRedisTemplate.opsForValue().set(key, String.valueOf(granted ? STATUS_GRANTED : 0),
                CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        return granted;
    }

    @Override
    public void assertDeviceDataViewable(String deviceName) {
        Long elderId = resolveElderIdByDeviceName(deviceName);
        if (elderId != null && !isPurposeGranted(elderId, ConsentPurpose.VITAL_SIGNS.name())) {
            log.info("拦截未授权健康数据查询：deviceName={}, elderId={}, purpose={}",
                    deviceName, elderId, ConsentPurpose.VITAL_SIGNS.name());
            throw new BaseException("consent", "4501", null, "未取得该用途的单独同意，无法查看健康数据");
        }
    }

    @Override
    public void assertDeviceDataCollectable(String deviceName) {
        if (!isEnforceEnabled(RULE_COLLECT_ENFORCE)) {
            return;
        }
        Long elderId = resolveElderIdByDeviceName(deviceName);
        if (elderId != null && consentRecordMapper.countValid(elderId, ConsentPurpose.VITAL_SIGNS.name()) == 0) {
            log.info("拦截未授权健康数据采集：deviceName={}, elderId={}", deviceName, elderId);
            throw new BaseException("consent", "4501", null, "未取得该用途的单独同意，无法写入健康数据");
        }
    }

    /**
     * 解析当前操作主体：C 端会员 → family；管理端 → admin。
     * 家属身份一律先做老人绑定归属校验（沿用 FR-3.18.03 的 ElderOwnershipGuard，授权层不替代它）。
     *
     * @param elderId 本次授权操作的老人 id
     */
    private Subject resolveSubject(Long elderId) {
        Long memberId = UserThreadLocal.getUserId();
        if (memberId != null) {
            elderOwnershipGuard.assertOwns(elderId);
            return new Subject(SUBJECT_FAMILY, memberId);
        }
        Long mgtUserId = UserThreadLocal.getMgtUserId();
        if (mgtUserId != null) {
            if (!adminProxyEnabled) {
                throw new BaseException("管理端代操作授权已停用，请由家属端发起");
            }
            return new Subject(SUBJECT_ADMIN, mgtUserId);
        }
        throw new BaseException("未登录，无法操作授权");
    }

    private void writeAudit(Long consentId, String action, Subject subject, String reason,
                            Integer beforeStatus, Integer afterStatus) {
        ConsentAudit audit = new ConsentAudit();
        audit.setConsentId(consentId);
        audit.setAction(action);
        audit.setOperator(subject.type + ":" + subject.id);
        audit.setOperateTime(LocalDateTime.now());
        audit.setReason(reason);
        audit.setBeforeStatus(beforeStatus);
        audit.setAfterStatus(afterStatus);
        consentAuditMapper.insert(audit);
    }

    private void evictCache(Long elderId, String purpose) {
        stringRedisTemplate.delete(cacheKey(elderId, purpose));
    }

    private String cacheKey(Long elderId, String purpose) {
        return CACHE_PREFIX + elderId + ":" + purpose;
    }

    private void assertElderId(Long elderId) {
        if (elderId == null) {
            throw new BaseException("请选择要授权的老人");
        }
    }

    private boolean isEnforceEnabled(String ruleCode) {
        return opsRuleConfigService.getInt(ruleCode, "enabled", 1) == 1;
    }

    /**
     * 设备 → 老人：device.location_type = 0 时 binding_location 存老人 id；
     * 未绑定老人 / 设备不存在返回 null（不拦截）。
     */
    private Long resolveElderIdByDeviceName(String deviceName) {
        if (StrUtil.isBlank(deviceName)) {
            return null;
        }
        String bindingLocation = deviceMapper.selectBindingLocationByDeviceName(deviceName);
        if (StrUtil.isBlank(bindingLocation)) {
            return null;
        }
        try {
            return Long.valueOf(bindingLocation.trim());
        } catch (NumberFormatException e) {
            log.warn("设备绑定位置不是老人 id，跳过授权校验：deviceName={}, bindingLocation={}",
                    deviceName, bindingLocation);
            return null;
        }
    }

    /** 授权书内容哈希：版本 + 最小必要字段集 + 老人 id（SHA-256 十六进制） */
    private String hash(String consentVersion, String dataScope, Long elderId) {
        return DigestUtil.sha256Hex(consentVersion + "|" + dataScope + "|" + elderId);
    }

    private static final class Subject {
        final String type;
        final Long id;

        Subject(String type, Long id) {
            this.type = type;
            this.id = id;
        }
    }
}
