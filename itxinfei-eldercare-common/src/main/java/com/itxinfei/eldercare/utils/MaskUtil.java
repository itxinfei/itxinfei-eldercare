package com.itxinfei.eldercare.utils;

import com.alibaba.fastjson.JSON;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 敏感字段脱敏工具（FR-3.22 审计日志配套，建议值待 Q-177）
 *
 * <p>规则（建议值，待业务确认）：
 * <ul>
 *   <li>按 key 名命中敏感词：手机号/证件/口令类保留前 3 后 4，中间打码；</li>
 *   <li>password/pwd/secret/token 等一律替换为 ******；</li>
 *   <li>金额类（money/amount/balance/price/salary）数值或数字串替换为 ***（具体规则待确认）；</li>
 *   <li>另对自由文本中的 11 位手机号、18 位身份证做正则兜底打码。</li>
 * </ul>
 *
 * @author itxinfei-eldercare
 */
public final class MaskUtil {

    private static final Logger log = LoggerFactory.getLogger(MaskUtil.class);

    /** 敏感 key 关键词（忽略大小写与下划线差异前，统一转小写比较） */
    private static final Set<String> SENSITIVE_KEYS = new HashSet<>(Arrays.asList(
            "idcard", "id_card", "certno", "cert_no", "mobile", "phone", "tel",
            "password", "pwd", "passwd", "secret", "token", "accesskey", "access_key",
            "money", "amount", "balance", "price", "salary", "bankcard", "bank_card"));

    private static final Set<String> SECRET_KEYS = new HashSet<>(Arrays.asList(
            "password", "pwd", "passwd", "secret", "token", "accesskey", "access_key"));

    private static final Set<String> MONEY_KEYS = new HashSet<>(Arrays.asList(
            "money", "amount", "balance", "price", "salary"));

    /** 11 位手机号（不含前后相邻数字） */
    private static final Pattern MOBILE_PATTERN = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    /** 18 位身份证（末位可为 X/x，不含前后相邻数字） */
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("(?<!\\d)\\d{17}[\\dXx](?!\\d)");

    private MaskUtil() {
    }

    /**
     * 对 JSON 字符串做脱敏：先按 key 递归打码，再对结果文本做正则兜底
     */
    public static String maskJson(String json) {
        if (json == null || json.isEmpty()) {
            return json;
        }
        try {
            Object parsed = JSON.parse(json);
            Object masked = maskObject(parsed);
            return maskPlaintext(JSON.toJSONString(masked));
        } catch (Exception e) {
            // 非标准 JSON（如异常文案）退化为纯文本正则打码
            return maskPlaintext(json);
        }
    }

    /**
     * 纯文本脱敏：手机号、身份证保留前 3 后 4
     */
    public static String maskPlaintext(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String result = replaceKeep(text, MOBILE_PATTERN);
        result = replaceKeep(result, ID_CARD_PATTERN);
        return result;
    }

    private static Object maskObject(Object obj) {
        if (obj instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) obj;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                Object value = entry.getValue();
                if (value == null) {
                    continue;
                }
                String key = String.valueOf(entry.getKey()).toLowerCase();
                if (SENSITIVE_KEYS.contains(key)) {
                    mapPutMasked((Map<Object, Object>) obj, entry.getKey(), value, key);
                } else {
                    maskObject(value);
                }
            }
            return obj;
        }
        if (obj instanceof List) {
            for (Object item : (List<?>) obj) {
                maskObject(item);
            }
        }
        return obj;
    }

    /**
     * HashMap 可原地改值；不可变 Map（如 JSONObject 部分场景）则跳过——fastjson JSONObject 是可写的。
     */
    private static void mapPutMasked(Map<Object, Object> map, Object key, Object value, String lowerKey) {
        if (SECRET_KEYS.contains(lowerKey)) {
            map.put(key, "******");
        } else if (MONEY_KEYS.contains(lowerKey)) {
            map.put(key, "***");
        } else if (value instanceof Number) {
            map.put(key, "***");
        } else {
            String v = String.valueOf(value);
            map.put(key, keepFirstLast(v));
        }
    }

    /** 保留前 3 后 4，中间 4 个 *；长度不足 8 一律 **** */
    private static String keepFirstLast(String value) {
        if (value == null) {
            return null;
        }
        int len = value.length();
        if (len <= 7) {
            return "****";
        }
        return value.substring(0, 3) + "****" + value.substring(len - 4);
    }

    /** 正则命中即保留前 3 后 4 替换 */
    private static String replaceKeep(String text, Pattern pattern) {
        Matcher matcher = pattern.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(sb, Matcher.quoteReplacement(keepFirstLast(matcher.group())));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
