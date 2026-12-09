package com.revisia.ai.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

import java.util.concurrent.Executor;

@Configuration
public class ServiceClientConfig {

    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClientBuilder() {
        return RestClient.builder();
    }

    @Bean(name = "explanationExecutor", destroyMethod = "shutdown")
    public Executor explanationExecutor(AiProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getSse().getExecutorThreads());
        executor.setMaxPoolSize(properties.getSse().getExecutorThreads());
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("explanation-");
        executor.initialize();
        return executor;
    }
}
