package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.base.PageResponse;
import com.itxinfei.eldercare.dto.OpsRuleConfigDto;
import com.itxinfei.eldercare.entity.OpsRuleConfig;
import com.itxinfei.eldercare.entity.OpsRuleConfigLog;
import com.itxinfei.eldercare.vo.OpsRuleConfigVo;

import java.util.List;

/**
 * 运营规则配置 Service（14.5.112 / FR-3.21.03）
 *
 * @author itxinfei-eldercare
 */
public interface OpsRuleConfigService {

    /** 条件列表（不分页） */
    List<OpsRuleConfig> selectList(OpsRuleConfig query);

    /** 分页列表 */
    PageResponse<OpsRuleConfigVo> pageList(OpsRuleConfig query, Integer pageNum, Integer pageSize);

    OpsRuleConfigVo getById(Long id);

    /**
     * 运行期读取规则值（FR-3.21.03）。
     * 先查缓存，未命中查库；未配置或停用返回 null，调用方走代码默认实现（14.5.112 F12）。
     *
     * @param ruleCode 规则键
     * @return 规则值 JSON；无可用配置返回 null
     */
    String getValue(String ruleCode);

    /**
     * 读取整数规则值（FR-3.21.03，14.5.112 F12：配置优先 + 默认兜底）。
     * 解析规则值 JSON 的指定字段；未配置 / 停用 / 字段缺失 / 解析失败一律返回代码默认值。
     *
     * @param ruleCode     规则键
     * @param field        JSON 字段名（如 max / hours / days）
     * @param defaultValue 代码默认值（兜底）
     * @return 规则值或默认值
     */
    int getInt(String ruleCode, String field, int defaultValue);

    /**
     * 读取字符串规则值（FR-3.21.03，14.5.112 F12：配置优先 + 默认兜底）。
     * 解析规则值 JSON 的指定字段；未配置 / 停用 / 字段缺失 / 解析失败一律返回代码默认值。
     *
     * @param ruleCode     规则键
     * @param field        JSON 字段名（如 window / scope / mode）
     * @param defaultValue 代码默认值（兜底）
     * @return 规则值或默认值
     */
    String getString(String ruleCode, String field, String defaultValue);

    Long save(OpsRuleConfigDto dto);

    void update(OpsRuleConfigDto dto);

    void remove(Long[] ids);

    /** 某规则的变更历史 */
    List<OpsRuleConfigLog> history(String ruleCode);

    /** 审计流水分页 */
    PageResponse<OpsRuleConfigLog> logPage(OpsRuleConfigLog query, Integer pageNum, Integer pageSize);
}
