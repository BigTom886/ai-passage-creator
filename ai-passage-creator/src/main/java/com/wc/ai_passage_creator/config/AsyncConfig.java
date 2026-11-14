package com.wc.ai_passage_creator.config;

import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class AsyncConfig {

    @Bean
    public ThreadPoolTaskExecutor articleExecutor()
    {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);   // 核心线程数
        executor.setMaxPoolSize(6);   // 最大线程数（流式任务会长时间占用线程）
        executor.setQueueCapacity(20);  // 队列容量
        executor.setThreadNamePrefix("article-executor-"); // 线程名称前缀
        // 队列满了拒绝新任务，而不是无限堆积
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        // 应用关闭时给正在生成的任务留一点收尾时间
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();

        return executor;
    }
}
