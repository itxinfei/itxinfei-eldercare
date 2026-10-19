package com.xfyl.service.impl;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSONObject;
import com.xfyl.constant.UserCacheConstant;
import com.xfyl.exception.BaseException;
import com.xfyl.service.LogoutService;
import com.xfyl.utils.UserThreadLocal;
import com.xfyl.vo.UserVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 *  退出接口实现
 */
@Component
public class LogoutServiceImpl implements LogoutService {

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Override
    public Boolean logout() {
        //修改点：管理端走 subject（含 username/userToken），小程序端走 LOCAL(userId) 不写 subject。
        //当 subject 为空时说明是小程序端或已无上下文，直接返回成功，避免 NPE 与登出失败。
        String subject = UserThreadLocal.getSubject();
        if (StrUtil.isBlank(subject)) {
            return true;
        }
        UserVo userVo = JSONObject.parseObject(subject, UserVo.class);
        if (userVo == null || StrUtil.isBlank(userVo.getUsername())) {
            return true;
        }
        //移除缓存：用户关联userToken
        String userTokenKey = UserCacheConstant.USER_TOKEN + userVo.getUsername();
        Boolean isDelete = redisTemplate.delete(userTokenKey);
        if (!isDelete) {
            throw new BaseException("退出失败！");
        }
        //语出缓存：userToken关联jwtToken
        String jwtTokenKey = UserCacheConstant.JWT_TOKEN + userVo.getUserToken();
        isDelete = redisTemplate.delete(jwtTokenKey);
        if (!isDelete) {
            throw new BaseException("退出失败！");
        }
        return isDelete;
    }
}
