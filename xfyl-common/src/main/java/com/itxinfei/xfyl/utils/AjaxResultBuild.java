package com.itxinfei.xfyl.utils;

import com.itxinfei.xfyl.base.IBasicEnum;
import com.itxinfei.xfyl.base.ResponseResult;
import com.itxinfei.xfyl.enums.BasicEnum;

import java.util.Date;

/**
 * 构造AjaxResult工具
 */
public class AjaxResultBuild {

    public static <T> ResponseResult<T> build(IBasicEnum basicEnumIntface, T t){

         //构建对象
        return new ResponseResult<>(
            basicEnumIntface.getCode(),
            basicEnumIntface.getMsg(),
            t
        );
    }

    /**
     * 公共成功响应方法
     * @param t
     * @param <T>
     * @return
     */
    public static <T> ResponseResult<T> successBuild(T t){
        return AjaxResultBuild.build(BasicEnum.SUCCEED,t);
    }

    /**
     * 公共失败响应方法
     * @param t
     * @param <T>
     * @return
     */
    public static <T> ResponseResult<T> failedBuild(T t){
        return AjaxResultBuild.build(BasicEnum.SYSYTEM_FAIL,t);
    }

}
