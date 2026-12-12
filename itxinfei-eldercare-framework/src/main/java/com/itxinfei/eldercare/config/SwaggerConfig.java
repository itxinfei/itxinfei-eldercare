package com.itxinfei.eldercare.config;

import com.itxinfei.eldercare.properties.SwaggerConfigProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger/OpenAPI 配置。
 * <p>
 * 修改点：项目已从 Knife4j 3.x + springfox 迁移到 springdoc-openapi（适配 Spring Boot 4），
 * 原实现基于 springfox Docket + @EnableKnife4j + WebMvcEndpointHandlerMapping 的配置已全部废弃。
 * springdoc 通过 application.yml 中 springdoc.* 属性自动配置，无需 Java Config Bean。
 * 此类仅保留 SwaggerConfigProperties 属性绑定，避免引用方编译报错。
 * </p>
 */
@Configuration
@EnableConfigurationProperties(SwaggerConfigProperties.class)
public class SwaggerConfig {
    // springdoc 自动配置，无需额外 Bean 定义
}