package com.revisia.ai.config;

import com.revisia.ai.grpc.AiGrpcService;
import com.revisia.ai.service.ExplanationService;
import com.revisia.ai.service.QuizGenerationService;
import io.grpc.Server;
import io.grpc.health.v1.HealthCheckResponse.ServingStatus;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.protobuf.services.HealthStatusManager;
import io.grpc.protobuf.services.ProtoReflectionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

@Configuration
@ConditionalOnProperty(name = "app.ai.grpc.enabled", havingValue = "true", matchIfMissing = true)
public class GrpcServerConfig {

    @Bean
    public HealthStatusManager grpcHealthStatusManager() {
        HealthStatusManager manager = new HealthStatusManager();
        manager.setStatus("", ServingStatus.SERVING);
        manager.setStatus("revisia.ai.v1.AiService", ServingStatus.SERVING);
        return manager;
    }

    @Bean(destroyMethod = "shutdown")
    public Server grpcServer(
            AiProperties properties,
            QuizGenerationService generationService,
            ExplanationService explanationService,
            HealthStatusManager healthStatusManager
    ) throws IOException {
        return NettyServerBuilder.forPort(properties.getGrpc().getPort())
                .addService(new AiGrpcService(generationService, explanationService))
                .addService(healthStatusManager.getHealthService())
                .addService(ProtoReflectionService.newInstance())
                .build()
                .start();
    }
}
