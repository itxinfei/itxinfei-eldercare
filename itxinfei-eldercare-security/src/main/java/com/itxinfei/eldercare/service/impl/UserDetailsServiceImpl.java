package com.itxinfei.eldercare.service.impl;

import com.itxinfei.eldercare.exception.BaseException;
import com.itxinfei.eldercare.service.UserService;
import com.itxinfei.eldercare.vo.UserAuth;
import com.itxinfei.eldercare.vo.UserVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/**
 *  用户明细信息服务
 */
@Component
public class UserDetailsServiceImpl implements UserDetailsService {

    @Autowired
    UserService userService;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        //这里我们默认使用账号密码登录,对于多种登录方式如何处理-->字符串分割
        UserVo userVo;
        try {
            userVo = userService.findUserVoForLogin(username);
        } catch (BaseException e) {
            // 修改点：用户不存在或已停用（data_state != 0）时，findUserVoForLogin 抛 BaseException。
            // 若直接向外抛，Spring Security 会包装为 InternalAuthenticationServiceException 并丢失消息，
            // 前端拿到 msg=null 的 500。这里统一转换为 UsernameNotFoundException，
            // 由 DaoAuthenticationProvider 归一化为“用户名或密码错误”，同时避免账号是否存在被枚举。
            throw new UsernameNotFoundException("用户名或密码错误");
        }
        return new UserAuth(userVo);
    }
}
