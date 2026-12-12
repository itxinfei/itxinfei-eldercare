package com.itxinfei.eldercare.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.itxinfei.eldercare.constant.UserCacheConstant;
import com.itxinfei.eldercare.properties.JwtTokenManagerProperties;
import com.itxinfei.eldercare.properties.SecurityConfigProperties;
import cn.hutool.core.util.StrUtil;
import com.itxinfei.eldercare.service.LoginLogService;
import com.itxinfei.eldercare.service.LoginService;
import com.itxinfei.eldercare.service.ResourceService;
import com.itxinfei.eldercare.service.RoleDeptService;
import com.itxinfei.eldercare.service.RoleService;
import com.itxinfei.eldercare.utils.BeanConv;
import com.itxinfei.eldercare.utils.JwtUtil;
import com.itxinfei.eldercare.vo.ResourceVo;
import com.itxinfei.eldercare.vo.RoleVo;
import com.itxinfei.eldercare.vo.UserAuth;
import com.itxinfei.eldercare.vo.UserVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 *  登录接口实现
 */
@Slf4j
@Component
public class LoginServiceImpl implements LoginService {

    @Autowired
    AuthenticationManager authenticationManager;

    @Autowired
    RoleService roleService;

    @Autowired
    ResourceService resourceService;

    @Autowired
    private JwtTokenManagerProperties jwtTokenManagerProperties;

    @Autowired
    RoleDeptService roleDeptService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private SecurityConfigProperties securityConfigProperties;

    @Autowired
    private LoginLogService loginLogService;

    @Override
    public UserVo login(UserVo userVo) {
        //用户认证
        // 修改点：登录失败/成功写入 login_log_suggested（FR-3.22.02），日志失败不影响认证主流程
        UserAuth userAuth;
        try {
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userVo.getUsername(), userVo.getPassword());
            Authentication authenticate = authenticationManager.authenticate(authentication);
            userAuth = (UserAuth) authenticate.getPrincipal();
        } catch (Exception e) {
            // 失败原因仅记固定文案 + 异常类型，不含明文口令（建议值待 Q-179）
            loginLogService.record(userVo == null ? null : userVo.getUsername(), 1, "账号或口令错误");
            throw e;
        }
        userAuth.setPassword("");
        UserVo userVoResult = BeanConv.toBean(userAuth, UserVo.class);

        //查询当前用户拥有的资源列表，方便授权过滤器进行校验
        List<ResourceVo> resourceVoList = resourceService.findResourceVoListByUserId(userVoResult.getId());
        Set<String> requestPaths = resourceVoList.stream()
                .filter(x -> "r".equals(x.getResourceType()))
                .map(ResourceVo::getRequestPath)
                .collect(Collectors.toSet());
        userVoResult.setResourceRequestPaths(requestPaths);

        //用户当前角色列表（含 dataScope，供数据权限切面使用）
        List<RoleVo> roleVoList = roleService.findRoleVoListByUserId(userVoResult.getId());
        Set<String> roleLabels = roleVoList
                .stream()
                .map(RoleVo::getLabel)
                .collect(Collectors.toSet());
        userVoResult.setRoleLabels(roleLabels);
        userVoResult.setRoleList(roleVoList);

        //userToken令牌颁布
        String userToken = UUID.randomUUID().toString();
        userVoResult.setUserToken(userToken);

        //构建载荷
        Map<String, Object> claims = new HashMap<>();
        String userVoJsonString = JSONObject.toJSONString(userVoResult);
        claims.put("currentUser", userVoJsonString);

        //jwtToken令牌颁布
        String jwtToken = JwtUtil.createJWT(jwtTokenManagerProperties.getBase64EncodedSecretKey(), jwtTokenManagerProperties.getTtl(), claims);

        //剔除缓存：用户关联userToken
        String userTokenKey = UserCacheConstant.USER_TOKEN + userVo.getUsername();
        long ttl = Long.valueOf(jwtTokenManagerProperties.getTtl()) / 1000;
        //key：username   value:uuid
        redisTemplate.opsForValue().set(userTokenKey, userToken, ttl, TimeUnit.SECONDS);

        //续期缓存：userToken关联jwtToken
        String jwtTokenKey = UserCacheConstant.JWT_TOKEN + userToken;
        //key：uuid   value:jwttoken
        redisTemplate.opsForValue().set(jwtTokenKey, jwtToken, ttl, TimeUnit.SECONDS);

        // 修改点：强制首次登录改密。若登录口令仍为系统默认口令，标记 needResetPwd=true，
        // 前端据此强制弹出修改密码弹窗，避免长期使用弱初始口令（默认口令已在配置文件中定义）。
        String defaulePassword = securityConfigProperties.getDefaulePassword();
        if (StrUtil.isNotBlank(defaulePassword) && defaulePassword.equals(userVo.getPassword())) {
            userVoResult.setNeedResetPwd(true);
        }

        // 登录成功日志（FR-3.22.02）：记录在返回前，失败由 LoginLogServiceImpl 内部吞掉
        loginLogService.record(userVoResult.getUsername(), 0, null);

        return userVoResult;
    }

    @Override
    public void logout(String userToken) {
        if (StrUtil.isBlank(userToken)) {
            return;
        }
        // 会话 uuid → jwt 的缓存 key
        String jwtTokenKey = UserCacheConstant.JWT_TOKEN + userToken;
        String jwtToken = redisTemplate.opsForValue().get(jwtTokenKey);

        // 在删除前先尝试解析出用户名，以便一并清掉"用户名→userToken"的剔除映射
        String username = null;
        if (StrUtil.isNotBlank(jwtToken)) {
            try {
                Map<String, Object> claims = JwtUtil.parseJWT(jwtTokenManagerProperties.getBase64EncodedSecretKey(), jwtToken);
                if (claims != null) {
                    Object currentUser = claims.get("currentUser");
                    if (currentUser != null) {
                        UserVo current = JSONObject.parseObject(String.valueOf(currentUser), UserVo.class);
                        username = current == null ? null : current.getUsername();
                    }
                }
            } catch (Exception e) {
                // JWT 解析失败不阻断登出，删除会话缓存本身已足以让 token 失效
                log.warn("登出时解析 JWT 获取用户名失败, userToken={}", userToken, e);
            }
        }

        // 断开 uuid→jwt：JwtAuthorizationManager 取不到 jwt 即拒绝，token 立即失效
        redisTemplate.delete(jwtTokenKey);
        if (StrUtil.isNotBlank(username)) {
            redisTemplate.delete(UserCacheConstant.USER_TOKEN + username);
            // 登出日志（FR-3.22.02，事件 2）
            loginLogService.record(username, 2, null);
        }
    }
}
