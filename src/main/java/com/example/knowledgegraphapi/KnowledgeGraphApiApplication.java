package com.example.knowledgegraphapi;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.boot.autoconfigure.domain.EntityScan;

@SpringBootApplication
@EnableJpaRepositories(basePackages = "com.example.knowledgegraphapi.repository")
@EntityScan(basePackages = "com.example.knowledgegraphapi.entity")
public class KnowledgeGraphApiApplication {

    public static void main(String[] args) {
        System.out.println("=== 开始启动SpringBoot应用 ===");
        SpringApplication.run(KnowledgeGraphApiApplication.class, args);
    }

    @Bean
    public CommandLineRunner checkServiceStatus() {
        return args -> {
            System.out.println("=== 服务状态检查 ===");
            System.out.println("✅ 服务已启动，使用数据库存储");
        };
    }
}