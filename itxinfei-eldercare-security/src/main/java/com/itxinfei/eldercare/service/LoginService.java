package com.itxinfei.eldercare.service;

import com.itxinfei.eldercare.vo.UserVo;

/**
 *  登录接口
 */
public interface LoginService {

    /***
     *  用户登录
     * @param userVo 登录信息
     * @return 登录成功后的用户信息（含 userToken）
     */
    UserVo login(UserVo userVo);

    /**
     * 用户退出（服务端登出）
     * 删除当前会话 uuid(userToken) 对应的 JWT 缓存，并尽可能解除"用户名→userToken"的剔除映射，
     * 使该 token 在 JWT 自然过期前就立即失效（前端单纯清本地缓存的"假登出"无法做到这点）。
     *
     * @param userToken 请求头 authorization 中携带的会话唯一标识(uuid)
     */
    void logout(String userToken);
}
