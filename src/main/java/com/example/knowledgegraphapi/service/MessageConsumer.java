package com.example.knowledgegraphapi.service;

import com.example.knowledgegraphapi.config.RabbitConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Slf4j
public class MessageConsumer {

    @Autowired
    private OperationService operationService;

    @Autowired
    private OrphanNodeService orphanNodeService;

    @Autowired
    private GraphService graphService;

    @Autowired
    private MetricsService metricsService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 消费操作历史消息
     */
    @RabbitListener(queues = RabbitConfig.OPERATION_HISTORY_QUEUE)
    public void handleOperationHistory(String message) {
        log.info("收到操作历史消息：{}", message);
        try {
            Map<String, Object> data = objectMapper.readValue(message, Map.class);
            String projectId = (String) data.get("projectId");
            String operationType = (String) data.get("operationType");
            Object operationData = data.get("operationData");

            operationService.recordOperation(projectId, operationType, operationData);
            log.info("操作历史已异步记录：项目ID={}", projectId);
        } catch (Exception e) {
            log.error("处理操作历史消息失败：{}", e.getMessage(), e);
        }
        metricsService.recordMessageConsume();
    }

    /**
     * 消费孤立节点扫描消息
     */
    @RabbitListener(queues = RabbitConfig.ORPHAN_SCAN_QUEUE)
    public void handleOrphanScan(String message) {
        log.info("收到孤立节点扫描消息：{}", message);
        try {
            Map<String, Object> data = objectMapper.readValue(message, Map.class);
            String projectId = (String) data.get("projectId");

            orphanNodeService.scanAndMarkOrphanNodes(projectId);
            log.info("孤立节点扫描已完成：项目ID={}", projectId);
        } catch (Exception e) {
            log.error("处理孤立节点扫描消息失败：{}", e.getMessage(), e);
        }
        metricsService.recordMessageConsume();
    }

    /**
     * 消费缓存清除消息
     */
    @RabbitListener(queues = RabbitConfig.CACHE_CLEAR_QUEUE)
    public void handleCacheClear(String message) {
        log.info("收到缓存清除消息：{}", message);
        try {
            Map<String, Object> data = objectMapper.readValue(message, Map.class);
            String projectId = (String) data.get("projectId");

            graphService.clearCache(projectId);
            log.info("缓存已异步清除：项目ID={}", projectId);
        } catch (Exception e) {
            log.error("处理缓存清除消息失败：{}", e.getMessage(), e);
        }
        metricsService.recordMessageConsume();
    }
}