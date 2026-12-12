package com.itxinfei.eldercare.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.entity.ContractTemplate;
import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.mapper.ContractTemplateMapper;
import com.itxinfei.eldercare.service.ContractTemplateService;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 合同模板服务实现（FR-3.20.01）
 * 建议值待业务确认：状态枚举 Q-181、与 contract 表兼容 Q-182。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class ContractTemplateServiceImpl implements ContractTemplateService {

    /** 状态：草稿 */
    private static final int STATUS_DRAFT = 0;
    /** 状态：启用 */
    private static final int STATUS_ENABLED = 1;
    /** 状态：停用 */
    private static final int STATUS_DISABLED = 2;

    /** 默认版本 */
    private static final String DEFAULT_VERSION = "v1.0";

    /** 变量占位符：${xxx} */
    private static final Pattern VAR_PATTERN = Pattern.compile("\\$\\{([a-zA-Z0-9_]+)}");

    @Resource
    private ContractTemplateMapper templateMapper;

    @Override
    public PageResponse<ContractTemplate> page(ContractTemplate query, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        Page<ContractTemplate> page = templateMapper.selectPage(query);
        return PageResponse.of(page, ContractTemplate.class);
    }

    @Override
    public List<ContractTemplate> list(ContractTemplate query) {
        return templateMapper.selectList(query);
    }

    @Override
    public List<ContractTemplate> enabledList() {
        return templateMapper.selectEnabledList();
    }

    @Override
    public ContractTemplate getById(Long id) {
        ContractTemplate entity = templateMapper.selectById(id);
        if (entity == null) {
            throw new BaseException("合同模板不存在");
        }
        return entity;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(ContractTemplate entity) {
        validateBase(entity, null);
        Long userId = UserThreadLocal.getMgtUserId();
        entity.setVersion(DEFAULT_VERSION);
        entity.setStatus(STATUS_DRAFT);
        entity.setCreateBy(userId);
        entity.setUpdateBy(userId);
        templateMapper.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void edit(ContractTemplate entity) {
        if (entity.getId() == null) {
            throw new BaseException("模板id不能为空");
        }
        ContractTemplate old = getById(entity.getId());
        validateBase(entity, old);
        // 编辑不直接改状态/版本，走 publish/disable/enable 动作
        entity.setStatus(null);
        entity.setVersion(old.getVersion());
        entity.setUpdateBy(UserThreadLocal.getMgtUserId());
        templateMapper.updateById(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id) {
        ContractTemplate entity = getById(id);
        if (entity.getStatus() != null && entity.getStatus() == STATUS_ENABLED) {
            throw new BaseException("模板已是启用状态");
        }
        // P3：正文 / 附件至少一项非空
        checkContent(entity);
        // P4：引用变量必须均已声明
        checkVariables(entity);
        Long userId = UserThreadLocal.getMgtUserId();
        templateMapper.updateStatus(id, STATUS_ENABLED, bumpVersion(entity.getVersion()), userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disable(Long id) {
        ContractTemplate entity = getById(id);
        if (entity.getStatus() == null || entity.getStatus() != STATUS_ENABLED) {
            throw new BaseException("只有启用状态的模板可以停用");
        }
        templateMapper.updateStatus(id, STATUS_DISABLED, entity.getVersion(), UserThreadLocal.getMgtUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enable(Long id) {
        ContractTemplate entity = getById(id);
        if (entity.getStatus() == null || entity.getStatus() != STATUS_DISABLED) {
            throw new BaseException("只有停用状态的模板可以重新启用");
        }
        checkContent(entity);
        checkVariables(entity);
        templateMapper.updateStatus(id, STATUS_ENABLED, entity.getVersion(), UserThreadLocal.getMgtUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long[] ids) {
        if (ids == null || ids.length == 0) {
            throw new BaseException("请选择要删除的模板");
        }
        templateMapper.deleteByIds(ids);
    }

    // ==================== 内部方法 ====================

    private void validateBase(ContractTemplate entity, ContractTemplate old) {
        if (isBlank(entity.getTemplateName())) {
            throw new BaseException("模板名称不能为空");
        }
        if (isBlank(entity.getTemplateCode())) {
            throw new BaseException("模板编码不能为空");
        }
        int count = templateMapper.countByCode(entity.getTemplateCode().trim(), entity.getId());
        if (count > 0) {
            throw new BaseException("模板编码已存在：" + entity.getTemplateCode().trim());
        }
    }

    /**
     * P3：正文 / 附件至少一项非空（建议口径，待确认）
     */
    private void checkContent(ContractTemplate entity) {
        if (isBlank(entity.getContentText()) && isBlank(entity.getFileUrl())) {
            throw new BaseException("发布前请填写模板正文或上传附件（至少一项）");
        }
    }

    /**
     * P4：正文中 ${变量} 必须都在 variables 清单中声明，否则拒绝发布（否定断言）
     */
    private void checkVariables(ContractTemplate entity) {
        Set<String> used = extractVariables(entity.getContentText());
        if (used.isEmpty()) {
            return;
        }
        for (String var : used) {
            if (!containsVariable(entity.getVariables(), var)) {
                throw new BaseException("存在未声明的变量：${" + var + "}，请先在变量清单中声明");
            }
        }
    }

    /**
     * 提取正文中所有 ${xxx} 变量名
     */
    private Set<String> extractVariables(String contentText) {
        Set<String> vars = new LinkedHashSet<>();
        if (isBlank(contentText)) {
            return vars;
        }
        Matcher matcher = VAR_PATTERN.matcher(contentText);
        while (matcher.find()) {
            vars.add(matcher.group(1));
        }
        return vars;
    }

    /**
     * 判断 variables（JSON 数组字符串或逗号分隔）是否声明了指定变量
     */
    private boolean containsVariable(String variables, String var) {
        if (isBlank(variables)) {
            return false;
        }
        String text = variables.replace("[", "").replace("]", "")
                .replace("\"", "").replace("'", "");
        for (String part : text.split(",")) {
            if (var.equals(part.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 版本末位 +1：v1.0 → v1.1；格式异常时返回原版本
     */
    private String bumpVersion(String version) {
        if (isBlank(version)) {
            return DEFAULT_VERSION;
        }
        String[] parts = version.trim().split("\\.");
        try {
            int last = Integer.parseInt(parts[parts.length - 1]);
            List<String> list = new ArrayList<>(List.of(parts));
            list.set(list.size() - 1, String.valueOf(last + 1));
            return String.join(".", list);
        } catch (NumberFormatException e) {
            log.warn("模板版本号格式异常，无法递增：{}", version);
            return version;
        }
    }

    private boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
