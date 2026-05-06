package com.example.knowledgegraphapi.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 业务指标埋点服务
 * 封装所有自定义指标的记录逻辑，供各 Service 调用
 */
@Service
@Slf4j
public class MetricsService {

    @Autowired
    private Counter nodeAddCounter;
    @Autowired
    private Counter nodeDeleteCounter;
    @Autowired
    private Counter nodeUpdateCounter;

    @Autowired
    private Counter relationAddCounter;
    @Autowired
    private Counter relationDeleteCounter;

    @Autowired
    private Counter projectCreateCounter;
    @Autowired
    private Counter projectDeleteCounter;

    @Autowired
    private Counter userLoginCounter;
    @Autowired
    private Counter userRegisterCounter;

    @Autowired
    private Counter searchCounter;

    @Autowired
    private Counter orphanScanCounter;
    @Autowired
    private Counter orphanCleanupCounter;

    @Autowired
    private Counter cacheHitCounter;
    @Autowired
    private Counter cacheMissCounter;

    @Autowired
    private Counter messagePublishCounter;
    @Autowired
    private Counter messageConsumeCounter;

    @Autowired
    private Counter undoCounter;
    @Autowired
    private Counter redoCounter;

    @Autowired
    private Timer graphDataLoadTimer;
    @Autowired
    private Timer searchTimer;
    @Autowired
    private Timer cacheOperationTimer;

    @Autowired
    private AtomicInteger activeNodeCount;
    @Autowired
    private AtomicInteger activeEdgeCount;
    @Autowired
    private AtomicInteger activeProjectCount;
    @Autowired
    private AtomicInteger orphanNodeCount;
    @Autowired
    private AtomicInteger onlineUserCount;

    // ========== 节点操作指标 ==========

    public void recordNodeAdd() {
        nodeAddCounter.increment();
        log.debug("指标埋点：节点添加");
    }

    public void recordNodeDelete() {
        nodeDeleteCounter.increment();
        log.debug("指标埋点：节点删除");
    }

    public void recordNodeUpdate() {
        nodeUpdateCounter.increment();
        log.debug("指标埋点：节点更新");
    }

    public void setActiveNodeCount(int count) {
        activeNodeCount.set(count);
    }

    // ========== 关系操作指标 ==========

    public void recordRelationAdd() {
        relationAddCounter.increment();
        log.debug("指标埋点：关系添加");
    }

    public void recordRelationDelete() {
        relationDeleteCounter.increment();
        log.debug("指标埋点：关系删除");
    }

    public void setActiveEdgeCount(int count) {
        activeEdgeCount.set(count);
    }

    // ========== 项目操作指标 ==========

    public void recordProjectCreate() {
        projectCreateCounter.increment();
        log.debug("指标埋点：项目创建");
    }

    public void recordProjectDelete() {
        projectDeleteCounter.increment();
        log.debug("指标埋点：项目删除");
    }

    public void setActiveProjectCount(int count) {
        activeProjectCount.set(count);
    }

    // ========== 用户操作指标 ==========

    public void recordUserLogin() {
        userLoginCounter.increment();
        log.debug("指标埋点：用户登录");
    }

    public void recordUserRegister() {
        userRegisterCounter.increment();
        log.debug("指标埋点：用户注册");
    }

    public void setOnlineUserCount(int count) {
        onlineUserCount.set(count);
    }

    public void incrementOnlineUser() {
        onlineUserCount.incrementAndGet();
    }

    public void decrementOnlineUser() {
        onlineUserCount.decrementAndGet();
    }

    // ========== 搜索操作指标 ==========

    public void recordSearch() {
        searchCounter.increment();
        log.debug("指标埋点：搜索");
    }

    public Timer.Sample startSearchTimer() {
        return Timer.start();
    }

    public void stopSearchTimer(Timer.Sample sample) {
        sample.stop(searchTimer);
    }

    // ========== 孤立节点操作指标 ==========

    public void recordOrphanScan() {
        orphanScanCounter.increment();
        log.debug("指标埋点：孤立节点扫描");
    }

    public void recordOrphanCleanup() {
        orphanCleanupCounter.increment();
        log.debug("指标埋点：孤立节点清理");
    }

    public void setOrphanNodeCount(int count) {
        orphanNodeCount.set(count);
    }

    // ========== 缓存操作指标 ==========

    public void recordCacheHit() {
        cacheHitCounter.increment();
        log.debug("指标埋点：缓存命中");
    }

    public void recordCacheMiss() {
        cacheMissCounter.increment();
        log.debug("指标埋点：缓存未命中");
    }

    public Timer.Sample startCacheTimer() {
        return Timer.start();
    }

    public void stopCacheTimer(Timer.Sample sample) {
        sample.stop(cacheOperationTimer);
    }

    // ========== 消息队列操作指标 ==========

    public void recordMessagePublish() {
        messagePublishCounter.increment();
        log.debug("指标埋点：消息发布");
    }

    public void recordMessageConsume() {
        messageConsumeCounter.increment();
        log.debug("指标埋点：消息消费");
    }

    // ========== 操作历史指标 ==========

    public void recordUndo() {
        undoCounter.increment();
        log.debug("指标埋点：撤销操作");
    }

    public void recordRedo() {
        redoCounter.increment();
        log.debug("指标埋点：重做操作");
    }

    // ========== 性能计时器 ==========

    public Timer.Sample startGraphDataLoadTimer() {
        return Timer.start();
    }

    public void stopGraphDataLoadTimer(Timer.Sample sample) {
        sample.stop(graphDataLoadTimer);
    }
}