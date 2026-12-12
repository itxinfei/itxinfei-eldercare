package com.itxinfei.eldercare.utils;

import cn.hutool.core.util.ObjectUtil;
import com.alibaba.fastjson.JSONObject;
import com.itxinfei.eldercare.base.BaseVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * subjectContent.java
 *  用户主体对象
 */
public class UserThreadLocal {

    private static final Logger log = LoggerFactory.getLogger(UserThreadLocal.class);


    /***
     *  创建线程局部userVO变量
     */
    public static ThreadLocal<String> subjectThreadLocal = new ThreadLocal<String>() {
        @Override
        protected String initialValue() {
            return null;
        }
    };


    // 提供线程局部变量set方法
    public static void setSubject(String subject) {

        subjectThreadLocal.set(subject);
    }
    // 提供线程局部变量get方法
    public static String getSubject() {

        return subjectThreadLocal.get();
    }

    //清空当前线程，防止内存溢出
    public static void removeSubject() {

        subjectThreadLocal.remove();
    }
    private static final ThreadLocal<Long> LOCAL = new ThreadLocal<>();

    private UserThreadLocal() {

    }

    /**
     * 将authUserInfo放到ThreadLocal中
     *
     * @param authUserInfo {@link Long}
     */
    public static void set(Long authUserInfo) {
        LOCAL.set(authUserInfo);
    }

    /**
     * 从ThreadLocal中获取authUserInfo
     */
    public static Long get() {
        return LOCAL.get();
    }

    /**
     * 从当前线程中删除authUserInfo
     */
    public static void remove() {
        LOCAL.remove();
    }

    /**
     * 从当前线程中获取前端用户id
     * @return 用户id
     */
    public static Long getUserId() {
        return LOCAL.get();
    }

    /**
     * 从当前线程中获取管理端用户id
     * @return 用户id
     */
    public static Long getMgtUserId() {
        String subject = subjectThreadLocal.get();
        if (ObjectUtil.isEmpty(subject)) {
            return null;
        }
        try {
            BaseVo baseVo = JSONObject.parseObject(subject, BaseVo.class);
            return baseVo == null ? null : baseVo.getId();
        } catch (Exception e) {
            log.error("获取用户ID失败", e);
            return null;
        }
    }

    /**
     * 修改点：统一清理全部线程局部变量（subjectThreadLocal + LOCAL）。
     * 项目存在两套 ThreadLocal（管理端 subject、小程序端 user），为避免请求因路径被 MVC 拦截器
     * 排除（如 /security/**、/customer/**）导致其中一套残留而引发用户串号/越权，提供统一清理入口，
     * 由 ThreadLocalClearFilter 在过滤器链 finally 中调用，覆盖所有请求路径。
     */
    public static void clearAll() {
        subjectThreadLocal.remove();
        LOCAL.remove();
    }


}
