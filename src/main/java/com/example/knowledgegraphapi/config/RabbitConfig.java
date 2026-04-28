package com.example.knowledgegraphapi.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    // 操作历史队列
    public static final String OPERATION_HISTORY_QUEUE = "operation.history.queue";
    public static final String OPERATION_HISTORY_EXCHANGE = "operation.history.exchange";
    public static final String OPERATION_HISTORY_ROUTING_KEY = "operation.history";

    // 孤立节点扫描队列
    public static final String ORPHAN_SCAN_QUEUE = "orphan.scan.queue";
    public static final String ORPHAN_SCAN_EXCHANGE = "orphan.scan.exchange";
    public static final String ORPHAN_SCAN_ROUTING_KEY = "orphan.scan";

    // 缓存清除队列
    public static final String CACHE_CLEAR_QUEUE = "cache.clear.queue";
    public static final String CACHE_CLEAR_EXCHANGE = "cache.clear.exchange";
    public static final String CACHE_CLEAR_ROUTING_KEY = "cache.clear";

    // ====== 操作历史 ======
    @Bean
    public Queue operationHistoryQueue() {
        return QueueBuilder.durable(OPERATION_HISTORY_QUEUE).build();
    }

    @Bean
    public DirectExchange operationHistoryExchange() {
        return new DirectExchange(OPERATION_HISTORY_EXCHANGE);
    }

    @Bean
    public Binding operationHistoryBinding() {
        return BindingBuilder.bind(operationHistoryQueue())
                .to(operationHistoryExchange())
                .with(OPERATION_HISTORY_ROUTING_KEY);
    }

    // ====== 孤立节点扫描 ======
    @Bean
    public Queue orphanScanQueue() {
        return QueueBuilder.durable(ORPHAN_SCAN_QUEUE).build();
    }

    @Bean
    public DirectExchange orphanScanExchange() {
        return new DirectExchange(ORPHAN_SCAN_EXCHANGE);
    }

    @Bean
    public Binding orphanScanBinding() {
        return BindingBuilder.bind(orphanScanQueue())
                .to(orphanScanExchange())
                .with(ORPHAN_SCAN_ROUTING_KEY);
    }

    // ====== 缓存清除 ======
    @Bean
    public Queue cacheClearQueue() {
        return QueueBuilder.durable(CACHE_CLEAR_QUEUE).build();
    }

    @Bean
    public DirectExchange cacheClearExchange() {
        return new DirectExchange(CACHE_CLEAR_EXCHANGE);
    }

    @Bean
    public Binding cacheClearBinding() {
        return BindingBuilder.bind(cacheClearQueue())
                .to(cacheClearExchange())
                .with(CACHE_CLEAR_ROUTING_KEY);
    }
}