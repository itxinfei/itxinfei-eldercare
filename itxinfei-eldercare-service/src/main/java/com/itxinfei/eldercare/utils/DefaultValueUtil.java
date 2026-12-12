package com.itxinfei.eldercare.utils;

/**
 * 默认值工具类。
 * <p>
 * 修改点：抽取 AiKnowledge/VideoDevice 等 Service 中重复的私有 defaultStatus/defaultOnlineStatus，
 * 统一"新增时未传状态则启用/离线"的默认语义。
 */
public class DefaultValueUtil {

    private DefaultValueUtil() {
    }

    /**
     * 启用状态默认值：新增时未传则启用。
     *
     * @param status 传入状态
     * @return 默认 1（启用）
     */
    public static Integer defaultStatus(Integer status) {
        return status == null ? 1 : status;
    }

    /**
     * 在线状态默认值：新增时未传则离线。
     *
     * @param onlineStatus 传入在线状态
     * @return 默认 0（离线）
     */
    public static Integer defaultOnlineStatus(Integer onlineStatus) {
        return onlineStatus == null ? 0 : onlineStatus;
    }
}
