package com.itxinfei.eldercare.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Configuration
public class ThreadPoolConfig {

    /**
     * 核心线程池大小
     */
    private static final int CORE_POOL_SIZE = Runtime.getRuntime().availableProcessors();

    /**
     * 最大可创建的线程数
     */
    private static final int MAX_POOL_SIZE = Runtime.getRuntime().availableProcessors() * 2;

    /**
     * 队列最大长度
     */
    private static final int QUEUE_CAPACITY = 50000;

    /**
     * 线程池维护线程所允许的空闲时间
     */
    private static final int KEEP_ALIVE_SECONDS = 60;

    @Bean
    public ExecutorService executorService(){
        AtomicInteger c = new AtomicInteger(1);
        LinkedBlockingQueue<Runnable> queue = new LinkedBlockingQueue<Runnable>(QUEUE_CAPACITY);
        return new ThreadPoolExecutor(
                CORE_POOL_SIZE,
                MAX_POOL_SIZE,
                KEEP_ALIVE_SECONDS,
                TimeUnit.MILLISECONDS,
                queue,
                r -> new Thread(r, "itxinfei-eldercare-pool-" + c.getAndIncrement()),
                // 修改点：原 DiscardPolicy 在队列满时静默丢弃任务（如 IoT 设备消息），
                // 改为 CallerRunsPolicy 由提交线程执行，反向压低消费速率，杜绝消息无声丢失
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    /**
     * Activiti 异步任务执行器（Spring TaskExecutor 主候选）：
     * 主类启用了 @EnableScheduling，Spring Boot 会自动注册 taskScheduler（ThreadPoolTaskScheduler 同时实现 TaskExecutor），
     * 与 Activiti 自动配置按 @ConditionalOnMissingBean(TaskExecutor.class) 注册的 taskExecutor 形成两个同类型候选，
     * 导致 Activiti springAsyncExecutor(TaskExecutor) 注入时 NoUniqueBeanDefinitionException 启动失败。
     * 这里显式声明 @Primary 的 TaskExecutor：本配置类先于自动配置处理，使 Activiti 的 taskExecutor 退避，
     * 同时给 TaskExecutor 注入点一个唯一的主候选。若不希望 Activiti 使用该线程池，可删除本 Bean 并改用
     * 排除 TaskSchedulingAutoConfiguration + 自定义 TaskScheduler 的方案。
     */
    @Bean
    @Primary
    public ThreadPoolTaskExecutor threadPoolTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(CORE_POOL_SIZE);
        executor.setMaxPoolSize(MAX_POOL_SIZE);
        executor.setQueueCapacity(QUEUE_CAPACITY);
        executor.setKeepAliveSeconds(KEEP_ALIVE_SECONDS);
        executor.setThreadNamePrefix("itxinfei-eldercare-task-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        return executor;
    }
}
