package com.itxinfei.eldercare.security;

import cn.hutool.core.util.ObjectUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.itxinfei.eldercare.constant.SecurityConstant;
import com.itxinfei.eldercare.constant.UserCacheConstant;
import com.itxinfei.eldercare.properties.JwtTokenManagerProperties;
import com.itxinfei.eldercare.utils.EmptyUtil;
import com.itxinfei.eldercare.utils.JwtUtil;
import com.itxinfei.eldercare.utils.UserThreadLocal;
import com.itxinfei.eldercare.vo.UserVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.util.UrlPathHelper;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 *  授权管理器
 */
@Slf4j
@Component
public class JwtAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    private AntPathMatcher antPathMatcher = new AntPathMatcher();

    /**
     * 路径解析工具：默认按 DispatcherServlet 同源方式解码、去矩阵参数(分号)。
     * 授权路径经它解析再 cleanPath 归一化，保证与实际 MVC 路由一致。
     */
    private static final UrlPathHelper URL_PATH_HELPER = new UrlPathHelper();

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private JwtTokenManagerProperties jwtTokenManagerProperties;

    /**
     * 本地缓存 TTL（毫秒）。用于吸收高并发下的 Redis 压力：
     * 命中缓存时跳过 2 次 Redis GET + JWT 解析 + UserVo JSON 反序列化。
     * 代价：踢人（单点登录）生效延迟不超过该值（标准 token 校验缓存模式，安全可接受）。
     */
    private static final long AUTH_CACHE_TTL_MS = 2000L;

    /**
     * 本地认证结果缓存：key=请求头中的 userToken(uuid)，value=解析后的上下文。
     * 使用访问有序的 LinkedHashMap 实现 LRU 上限，配合 TTL 防止内存无限增长。
     */
    private final Map<String, AuthCacheEntry> localCache =
            Collections.synchronizedMap(new LinkedHashMap<String, AuthCacheEntry>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, AuthCacheEntry> eldest) {
                    return size() > 10000;
                }
            });

    /**
     * 缓存的认证上下文（不可变，线程安全）
     */
    private static final class AuthCacheEntry {
        final UserVo userVo;
        final String jwtToken;
        final String currentUserJson;
        final String currentUserToken;
        /** jwt 自身过期时间戳(ms)，命中缓存时仍用于过期判定 */
        final long jwtExpireAt;
        /** 本地缓存过期时间戳(ms) */
        final long cacheExpireAt;

        AuthCacheEntry(UserVo userVo, String jwtToken, String currentUserJson,
                       String currentUserToken, long jwtExpireAt, long cacheExpireAt) {
            this.userVo = userVo;
            this.jwtToken = jwtToken;
            this.currentUserJson = currentUserJson;
            this.currentUserToken = currentUserToken;
            this.jwtExpireAt = jwtExpireAt;
            this.cacheExpireAt = cacheExpireAt;
        }
    }



    // Spring Security 7：AuthorizationManager 的 check 方法已移除，抽象方法改为 authorize，
    // 返回类型由 AuthorizationDecision 改为其父接口 AuthorizationResult（方法体逻辑不变）
    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication,
                                         RequestAuthorizationContext requestAuthorizationContext) {
        //用户当前请求路径
        String method = requestAuthorizationContext.getRequest().getMethod();
        // 修改点：授权路径与 DispatcherServlet 路由同源——经 UrlPathHelper 解码/去分号，再 cleanPath 归一化。
        // 原实现直接取未归一化的 getRequestURI，可用 /contract/../user/list 让前缀通配(GET/contract/**)放行，
        // 而 Tomcat 归一化后实际路由到 /user/list，造成接口级提权。
        String lookupPath = URL_PATH_HELPER.getPathWithinApplication(requestAuthorizationContext.getRequest());
        String requestURI = org.springframework.util.StringUtils.cleanPath(lookupPath);
        // 归一化后仍含 ".." 表示试图越出应用根目录，直接拒绝
        if (requestURI.contains("..")) {
            log.warn("请求路径越根，拒绝访问: {}", lookupPath);
            return new AuthorizationDecision(false);
        }
        String targetUrl = (method+requestURI);

        //获得请求中的认证后传递过来的userToken
        String userToken = requestAuthorizationContext.getRequest().getHeader(SecurityConstant.USER_TOKEN);

        //如果userToken为空,则当前请求不合法
        if (EmptyUtil.isNullOrEmpty(userToken)){
            return new AuthorizationDecision(false);
        }

        // 修改点：本地缓存命中则跳过 2 次 Redis GET + JWT 解析 + UserVo JSON 反序列化，降低高并发 Redis 压力
        long now = System.currentTimeMillis();
        AuthCacheEntry cached = localCache.get(userToken);
        if (cached != null && cached.cacheExpireAt <= now) {
            // 缓存已过期，移除并视为未命中（防止低流量时过期条目堆积）
            localCache.remove(userToken);
            cached = null;
        }

        String jwtToken;
        String currentUserJson;
        String currentUserToken;
        UserVo userVo;
        long jwtExpireAt = 0;

        if (cached != null) {
            // 命中缓存：仍做 jwt 过期判定（踢人延迟不超过 AUTH_CACHE_TTL_MS）
            if (cached.jwtExpireAt <= now) {
                return new AuthorizationDecision(false);
            }
            userVo = cached.userVo;
            jwtToken = cached.jwtToken;
            currentUserJson = cached.currentUserJson;
            currentUserToken = cached.currentUserToken;
            jwtExpireAt = cached.jwtExpireAt;
        } else {
            // 全量校验（与原逻辑一致）：jwtTokenKey GET、parseJWT、JSON.parseObject、踢人校验 GET
            String jwtTokenKey = UserCacheConstant.JWT_TOKEN+userToken;
            //key:uuid
            jwtToken = redisTemplate.opsForValue().get(jwtTokenKey);

            //如果jwtToken为空,则当前请求不合法
            if (EmptyUtil.isNullOrEmpty(jwtToken)){
                return new AuthorizationDecision(false);
            }

            //校验jwtToken是否合法
            Map<String, Object> cla = JwtUtil.parseJWT(jwtTokenManagerProperties.getBase64EncodedSecretKey(), jwtToken);
            if (ObjectUtil.isEmpty(cla)) {
                //token失效
                return new AuthorizationDecision(false);
            }

            //如果校验jwtToken通过，则获得userVo对象
            currentUserJson = String.valueOf(cla.get("currentUser"));
            userVo = JSONObject.parseObject(currentUserJson, UserVo.class);
            if (ObjectUtil.isEmpty(userVo) || EmptyUtil.isNullOrEmpty(userVo.getUsername())) {
                return new AuthorizationDecision(false);
            }

            //用户剔除校验:redis中最新的userToken与出入的userToken不符合，则认为当前用户被后续用户剔除
            //key:username  value：uuid
            currentUserToken = redisTemplate.opsForValue().get(UserCacheConstant.USER_TOKEN + userVo.getUsername());
            if (!userToken.equals(currentUserToken)){
                return new AuthorizationDecision(false);
            }

            // 修改点：原 redisTemplate.getExpire(jwtTokenKey) 每次请求多一次 Redis IO；
            // 改为直接使用 JWT 自带的 exp 声明计算剩余时间，消除该次 Redis IO。
            // java-jwt 迁移后 payload 的 exp 为秒级数字，×1000 转毫秒与 jwtExpireAt 口径一致
            Object exp = cla.get("exp");
            jwtExpireAt = exp instanceof Number ? ((Number) exp).longValue() * 1000 : 0L;
            localCache.put(userToken, new AuthCacheEntry(userVo, jwtToken, currentUserJson,
                    currentUserToken, jwtExpireAt, now + AUTH_CACHE_TTL_MS));
        }

        //如果当前UserToken存活时间少于10分钟，则进行续期
        // 修改点：剩余时间由 JWT exp 声明计算（原 getExpire Redis IO 已移除）
        long remainSeconds = (jwtExpireAt - now) / 1000;
        if (remainSeconds <= 600 && remainSeconds >= 0) {
            String jwtTokenKey = UserCacheConstant.JWT_TOKEN+userToken;
            //jwt生成的token也会过期，所以需要重新生成jwttoken
            Map<String, Object> claims = new HashMap<>();
            claims.put("currentUser", currentUserJson);

            //jwtToken令牌颁布（ttl 单位：毫秒）
            String newJwtToken = JwtUtil.createJWT(jwtTokenManagerProperties.getBase64EncodedSecretKey(), jwtTokenManagerProperties.getTtl(), claims);
            long ttl = Long.valueOf(jwtTokenManagerProperties.getTtl()) / 1000;

            redisTemplate.opsForValue().set(jwtTokenKey, newJwtToken, ttl, TimeUnit.SECONDS);
            redisTemplate.expire(UserCacheConstant.USER_TOKEN + userVo.getUsername(), ttl, TimeUnit.SECONDS);
        }

        // 将当前用户放入线程上下文，供业务层使用
        UserThreadLocal.setSubject(currentUserJson);

        // 超级管理员拥有全部权限
        // 修改点：原按 username=="admin" 硬编码判定，与库中超管账号 admin@qq.com（角色 label=admin）不符，
        // 导致超管对所有新接口都要逐条登记资源才能访问。改为按角色 label 数据驱动判定，兼容旧口径回退。
        if (isSuperAdmin(userVo)) {
            return new AuthorizationDecision(true);
        }

        // 修改点：菜单/按钮是“查询当前登录人自身权限”的接口，数据完全由已认证的 token 身份决定，
        // 且这两条路径未登记在 sys_resource 中，若按资源权限匹配普通用户必然 403、登录后无法拿到路由。
        // 因此认证通过即放行（仍要求携带合法 token，非匿名放行）。
        if (antPathMatcher.match("/resource/menus", requestURI)
                || antPathMatcher.match("/resource/myButten", requestURI)
                || antPathMatcher.match("/resource/myButten/**", requestURI)) {
            return new AuthorizationDecision(true);
        }

        // 当前用户资源是否包含当前 URL（requestPath 格式：METHOD+URI，如 GET/user/list）
        if (EmptyUtil.isNullOrEmpty(userVo.getResourceRequestPaths())) {
            log.warn("用户:{}无任何资源权限，拒绝访问:{}", userVo.getUsername(), targetUrl);
            return new AuthorizationDecision(false);
        }
        for (String resourceRequestPath : userVo.getResourceRequestPaths()) {
            if (EmptyUtil.isNullOrEmpty(resourceRequestPath)) {
                continue;
            }
            // 修改点：历史数据中 request_path 存在“GET /user/current-user”这类带空格写法，
            // 而 targetUrl 为 method+URI（无空格），直接匹配永不相等，导致已授权接口被误判无权限。
            // 统一去除空白后再匹配。
            boolean isMatch = antPathMatcher.match(resourceRequestPath.replaceAll("\\s+", ""), targetUrl);
            if (isMatch) {
                log.info("用户:{}拥有targetUrl权限:{}", userVo.getUsername(), targetUrl);
                return new AuthorizationDecision(true);
            }
        }

        log.warn("用户:{}无权限访问:{}", userVo.getUsername(), targetUrl);
        return new AuthorizationDecision(false);
    }

    /**
     * 是否超级管理员：按角色 label=admin 数据驱动判定（sys_role.label 后台可改），
     * 兼容旧口径 username=="admin"。
     */
    private boolean isSuperAdmin(UserVo userVo) {
        if (userVo == null) {
            return false;
        }
        Set<String> labels = userVo.getRoleLabels();
        if (labels != null && !labels.isEmpty()) {
            return labels.contains("admin");
        }
        return "admin".equals(userVo.getUsername());
    }

}
