package com.itxinfei.eldercare.config;

import com.github.pagehelper.PageInterceptor;
import com.itxinfei.eldercare.intercept.AutoFillInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Properties;

/**
 * MyBatis / MyBatis-Plus 配置。
 * <p>
 * 说明：项目已渐进引入 MyBatis-Plus（mybatis-plus-boot-starter 替换 mybatis-spring-boot-starter），
 * PageHelper 分页插件在此手动注册（旧 starter 移除后其自动配置不再生效），
 * MyBatis-Plus 自动配置会收集本类注册的所有 Interceptor（含自动填充、分页）注入 SqlSessionFactory。
 */
@Configuration
public class MybatisConfig {

    /***
     *  自动填充拦截器
     */
    @Bean
    public AutoFillInterceptor autoFillInterceptor(){
        return new AutoFillInterceptor();
    }

    /**
     * PageHelper 分页拦截器（手动注册，保持全项目 PageHelper.startPage 分页能力）。
     *
     * @return 分页拦截器
     */
    @Bean
    public PageInterceptor pageInterceptor() {
        PageInterceptor pageInterceptor = new PageInterceptor();
        Properties properties = new Properties();
        properties.setProperty("helperDialect", "mysql");
        properties.setProperty("reasonable", "true");
        properties.setProperty("supportMethodsArguments", "true");
        pageInterceptor.setProperties(properties);
        return pageInterceptor;
    }

}
