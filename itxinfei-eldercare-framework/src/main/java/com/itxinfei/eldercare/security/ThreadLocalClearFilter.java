package com.itxinfei.eldercare.security;

import com.itxinfei.eldercare.utils.UserThreadLocal;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import java.io.IOException;

/**
 * 修改点：线程局部变量统一清理过滤器。
 * 项目在 Security 授权（JwtAuthorizationManager）与 MVC 拦截器中都会向 UserThreadLocal 写入用户主体，
 * 但部分路径（/security/**、/customer/**）被 WebMvcConfig 排除出 MVC 拦截器，导致对应 ThreadLocal
 * 在异常或特定路径下无法清理，引发线程复用时的用户串号/越权。
 * 本过滤器以最高优先级包裹整个请求，无论是否经过 MVC 拦截器、是否抛异常，均在 finally 中统一清理。
 */
@Component
@Order(Integer.MIN_VALUE)
public class ThreadLocalClearFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        try {
            chain.doFilter(request, response);
        } finally {
            UserThreadLocal.clearAll();
        }
    }
}
