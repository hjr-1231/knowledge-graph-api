package com.example.knowledgegraphapi.service;

import com.example.knowledgegraphapi.config.RabbitConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@Slf4j
public class MessageProducer {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private MetricsService metricsService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 发送操作历史消息
     */
    public void sendOperationHistory(String projectId, String operationType, Object operationData) {
        try {
            Map<String, Object> message = Map.of(
                    "projectId", projectId,
                    "operationType", operationType,
                    "operationData", operationData,
                    "timestamp", System.currentTimeMillis()
            );
            String json = objectMapper.writeValueAsString(message);
            rabbitTemplate.convertAndSend(
                    RabbitConfig.OPERATION_HISTORY_EXCHANGE,
                    RabbitConfig.OPERATION_HISTORY_ROUTING_KEY,
                    json
            );
            log.info("操作历史消息已发送：项目ID={}，类型={}", projectId, operationType);
        } catch (Exception e) {
            log.error("发送操作历史消息失败：{}", e.getMessage(), e);
        }
        metricsService.recordMessagePublish();
    }

    /**
     * 发送孤立节点扫描消息
     */
    public void sendOrphanScan(String projectId) {
        try {
            Map<String, Object> message = Map.of(
                    "projectId", projectId,
                    "timestamp", System.currentTimeMillis()
            );
            String json = objectMapper.writeValueAsString(message);
            rabbitTemplate.convertAndSend(
                    RabbitConfig.ORPHAN_SCAN_EXCHANGE,
                    RabbitConfig.ORPHAN_SCAN_ROUTING_KEY,
                    json
            );
            log.info("孤立节点扫描消息已发送：项目ID={}", projectId);
        } catch (Exception e) {
            log.error("发送孤立节点扫描消息失败：{}", e.getMessage(), e);
        }
        metricsService.recordMessagePublish();
    }

    /**
     * 发送缓存清除消息
     */
    public void sendCacheClear(String projectId) {
        try {
            Map<String, Object> message = Map.of(
                    "projectId", projectId,
                    "timestamp", System.currentTimeMillis()
            );
            String json = objectMapper.writeValueAsString(message);
            rabbitTemplate.convertAndSend(
                    RabbitConfig.CACHE_CLEAR_EXCHANGE,
                    RabbitConfig.CACHE_CLEAR_ROUTING_KEY,
                    json
            );
            log.info("缓存清除消息已发送：项目ID={}", projectId);
        } catch (Exception e) {
            log.error("发送缓存清除消息失败：{}", e.getMessage(), e);
        }
        metricsService.recordMessagePublish();
    }
}