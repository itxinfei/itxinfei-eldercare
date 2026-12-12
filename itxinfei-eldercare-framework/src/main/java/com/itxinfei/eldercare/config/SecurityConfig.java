package com.itxinfei.eldercare.config;

import com.itxinfei.eldercare.properties.SecurityConfigProperties;
import com.itxinfei.eldercare.security.JwtAuthorizationManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

/**
 *  权限核心配置类
 */
@Configuration
@EnableConfigurationProperties(SecurityConfigProperties.class)
public class SecurityConfig  {

    @Autowired
    SecurityConfigProperties securityConfigProperties;

    @Autowired
    JwtAuthorizationManager jwtAuthorizationManager;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        //忽略地址
        List<String> ignoreUrl = securityConfigProperties.getIgnoreUrl();
        // Spring Security 7：antMatchers 已移除改 requestMatchers；无参链式 API（csrf()/headers() 等）
        // 全部改为 lambda Customizer 风格，否则编译报"方法不存在"
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers(ignoreUrl.toArray(new String[0]))
                        .permitAll()
                        // 登出端点放行：登出仅按请求头中的会话 uuid 删除其自身缓存，无需也不应要求资源权限，
                        // 否则普通用户因资源表不含该路径而无法登出
                        .requestMatchers("/security/logout").permitAll()
                        .anyRequest().access(jwtAuthorizationManager))
                .csrf(csrf -> csrf.disable())
                //关闭session
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                //关闭缓存（Security 7：cacheControl() 也改为接收 Customizer 参数）
                .headers(headers -> headers.cacheControl(cache -> cache.disable()));

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return  authenticationConfiguration.getAuthenticationManager();
    }

    /**
     * BCrypt密码编码
     * @return
     */
    @Bean
    public BCryptPasswordEncoder bcryptPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }

}