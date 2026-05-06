package com.example.knowledgegraphapi.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.binder.MeterBinder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Micrometer 指标配置类
 * 注册自定义业务指标：节点操作、关系操作、缓存命中率等
 */
@Configuration
@Slf4j
public class MicrometerConfig {

    @Autowired
    private MeterRegistry meterRegistry;

    // ========== 节点操作计数器 ==========
    @Bean
    public Counter nodeAddCounter() {
        return Counter.builder("knowledge.graph.node.add")
                .description("节点添加次数")
                .tag("type", "node")
                .tag("operation", "add")
                .register(meterRegistry);
    }

    @Bean
    public Counter nodeDeleteCounter() {
        return Counter.builder("knowledge.graph.node.delete")
                .description("节点删除次数")
                .tag("type", "node")
                .tag("operation", "delete")
                .register(meterRegistry);
    }

    @Bean
    public Counter nodeUpdateCounter() {
        return Counter.builder("knowledge.graph.node.update")
                .description("节点更新次数")
                .tag("type", "node")
                .tag("operation", "update")
                .register(meterRegistry);
    }

    // ========== 关系操作计数器 ==========
    @Bean
    public Counter relationAddCounter() {
        return Counter.builder("knowledge.graph.relation.add")
                .description("关系添加次数")
                .tag("type", "relation")
                .tag("operation", "add")
                .register(meterRegistry);
    }

    @Bean
    public Counter relationDeleteCounter() {
        return Counter.builder("knowledge.graph.relation.delete")
                .description("关系删除次数")
                .tag("type", "relation")
                .tag("operation", "delete")
                .register(meterRegistry);
    }

    // ========== 项目操作计数器 ==========
    @Bean
    public Counter projectCreateCounter() {
        return Counter.builder("knowledge.graph.project.create")
                .description("项目创建次数")
                .tag("type", "project")
                .tag("operation", "create")
                .register(meterRegistry);
    }

    @Bean
    public Counter projectDeleteCounter() {
        return Counter.builder("knowledge.graph.project.delete")
                .description("项目删除次数")
                .tag("type", "project")
                .tag("operation", "delete")
                .register(meterRegistry);
    }

    // ========== 用户操作计数器 ==========
    @Bean
    public Counter userLoginCounter() {
        return Counter.builder("knowledge.graph.user.login")
                .description("用户登录次数")
                .tag("type", "user")
                .tag("operation", "login")
                .register(meterRegistry);
    }

    @Bean
    public Counter userRegisterCounter() {
        return Counter.builder("knowledge.graph.user.register")
                .description("用户注册次数")
                .tag("type", "user")
                .tag("operation", "register")
                .register(meterRegistry);
    }

    // ========== 搜索操作计数器 ==========
    @Bean
    public Counter searchCounter() {
        return Counter.builder("knowledge.graph.search")
                .description("搜索次数")
                .tag("type", "search")
                .register(meterRegistry);
    }

    // ========== 孤立节点操作计数器 ==========
    @Bean
    public Counter orphanScanCounter() {
        return Counter.builder("knowledge.graph.orphan.scan")
                .description("孤立节点扫描次数")
                .tag("type", "orphan")
                .tag("operation", "scan")
                .register(meterRegistry);
    }

    @Bean
    public Counter orphanCleanupCounter() {
        return Counter.builder("knowledge.graph.orphan.cleanup")
                .description("孤立节点清理次数")
                .tag("type", "orphan")
                .tag("operation", "cleanup")
                .register(meterRegistry);
    }

    // ========== 缓存操作计数器 ==========
    @Bean
    public Counter cacheHitCounter() {
        return Counter.builder("knowledge.graph.cache.hit")
                .description("缓存命中次数")
                .tag("type", "cache")
                .tag("result", "hit")
                .register(meterRegistry);
    }

    @Bean
    public Counter cacheMissCounter() {
        return Counter.builder("knowledge.graph.cache.miss")
                .description("缓存未命中次数")
                .tag("type", "cache")
                .tag("result", "miss")
                .register(meterRegistry);
    }

    // ========== 消息队列计数器 ==========
    @Bean
    public Counter messagePublishCounter() {
        return Counter.builder("knowledge.graph.message.publish")
                .description("消息发布次数")
                .tag("type", "message")
                .tag("operation", "publish")
                .register(meterRegistry);
    }

    @Bean
    public Counter messageConsumeCounter() {
        return Counter.builder("knowledge.graph.message.consume")
                .description("消息消费次数")
                .tag("type", "message")
                .tag("operation", "consume")
                .register(meterRegistry);
    }

    // ========== 操作历史计数器 ==========
    @Bean
    public Counter undoCounter() {
        return Counter.builder("knowledge.graph.operation.undo")
                .description("撤销操作次数")
                .tag("type", "operation")
                .tag("operation", "undo")
                .register(meterRegistry);
    }

    @Bean
    public Counter redoCounter() {
        return Counter.builder("knowledge.graph.operation.redo")
                .description("重做操作次数")
                .tag("type", "operation")
                .tag("operation", "redo")
                .register(meterRegistry);
    }

    // ========== 定时器（记录操作耗时） ==========
    @Bean
    public Timer graphDataLoadTimer() {
        return Timer.builder("knowledge.graph.data.load")
                .description("图谱数据加载耗时")
                .tag("type", "performance")
                .register(meterRegistry);
    }

    @Bean
    public Timer searchTimer() {
        return Timer.builder("knowledge.graph.search.time")
                .description("搜索操作耗时")
                .tag("type", "performance")
                .register(meterRegistry);
    }

    @Bean
    public Timer cacheOperationTimer() {
        return Timer.builder("knowledge.graph.cache.operation")
                .description("缓存操作耗时")
                .tag("type", "performance")
                .register(meterRegistry);
    }

    // ========== Gauge（实时数值指标） ==========
    @Bean
    public AtomicInteger activeNodeCount() {
        AtomicInteger count = new AtomicInteger(0);
        Gauge.builder("knowledge.graph.node.active.count", count, AtomicInteger::get)
                .description("当前活跃节点数")
                .tag("type", "gauge")
                .register(meterRegistry);
        return count;
    }

    @Bean
    public AtomicInteger activeEdgeCount() {
        AtomicInteger count = new AtomicInteger(0);
        Gauge.builder("knowledge.graph.edge.active.count", count, AtomicInteger::get)
                .description("当前活跃关系数")
                .tag("type", "gauge")
                .register(meterRegistry);
        return count;
    }

    @Bean
    public AtomicInteger activeProjectCount() {
        AtomicInteger count = new AtomicInteger(0);
        Gauge.builder("knowledge.graph.project.active.count", count, AtomicInteger::get)
                .description("当前活跃项目数")
                .tag("type", "gauge")
                .register(meterRegistry);
        return count;
    }

    @Bean
    public AtomicInteger orphanNodeCount() {
        AtomicInteger count = new AtomicInteger(0);
        Gauge.builder("knowledge.graph.orphan.node.count", count, AtomicInteger::get)
                .description("当前孤立节点数")
                .tag("type", "gauge")
                .register(meterRegistry);
        return count;
    }

    @Bean
    public AtomicInteger onlineUserCount() {
        AtomicInteger count = new AtomicInteger(0);
        Gauge.builder("knowledge.graph.user.online.count", count, AtomicInteger::get)
                .description("当前在线用户数")
                .tag("type", "gauge")
                .register(meterRegistry);
        return count;
    }
}