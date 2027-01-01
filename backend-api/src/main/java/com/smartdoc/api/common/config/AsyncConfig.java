package com.smartdoc.api.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class AsyncConfig {

    /**
     * Both the pool and the queue are bounded: a burst of uploads is rejected instead of filling the memory.
     */
    @Bean
    ThreadPoolTaskExecutor ingestExecutor(
            @Value("${app.ingest.threads}") int threads,
            @Value("${app.ingest.queue-capacity}") int queueCapacity) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("ingest-");
        return executor;
    }

    @Bean
    ThreadPoolTaskExecutor cleanupExecutor(
            @Value("${app.cleanup.threads}") int threads,
            @Value("${app.cleanup.queue-capacity}") int queueCapacity){
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(threads);
        executor.setMaxPoolSize(threads);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("cleanup-");
        return executor;

    }
}
