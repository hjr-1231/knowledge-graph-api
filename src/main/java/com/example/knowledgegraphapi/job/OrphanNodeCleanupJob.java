package com.example.knowledgegraphapi.job;

import com.example.knowledgegraphapi.service.OrphanNodeService;
import com.example.knowledgegraphapi.service.ProjectService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 孤立节点清理 XXL-JOB 任务
 */
@Component
@Slf4j
public class OrphanNodeCleanupJob {

    @Autowired
    private OrphanNodeService orphanNodeService;

    @Autowired
    private ProjectService projectService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 定时扫描孤立节点
     * 执行器：每天凌晨 3 点执行
     * Cron: 0 0 3 * * ?
     */
    @XxlJob("scanOrphanNodesJob")
    public void scanOrphanNodesJob() throws Exception {
        log.info("====== 开始执行孤立节点扫描任务 ======");

        try {
            Map<String, Object> result = orphanNodeService.scanAndMarkOrphanNodes(null);

            if (Boolean.TRUE.equals(result.get("success"))) {
                log.info("孤立节点扫描完成：{}", result.get("message"));
            } else {
                log.error("孤立节点扫描失败：{}", result.get("message"));
                throw new RuntimeException((String) result.get("message"));
            }

        } catch (Exception e) {
            log.error("孤立节点扫描任务执行异常", e);
            throw e;
        }

        log.info("====== 孤立节点扫描任务执行结束 ======");
    }

    /**
     * 清理长期孤立节点（超过7天）
     * 执行器：每周日凌晨 4 点执行
     * Cron: 0 0 4 ? * 1
     */
    @XxlJob("cleanupOrphanNodesJob")
    public void cleanupOrphanNodesJob() throws Exception {
        log.info("====== 开始执行孤立节点清理任务 ======");

        try {
            // 获取所有项目，解析 JSON 字符串
            String projectsJson = projectService.getAllProjects();
            List<Map<String, Object>> projects = objectMapper.readValue(
                    projectsJson, new TypeReference<List<Map<String, Object>>>() {});

            int totalDeleted = 0;
            for (Map<String, Object> project : projects) {
                // 注意：JSON 字段是 id，对应 projectId
                String projectId = (String) project.get("id");
                String projectName = (String) project.get("name");

                Map<String, Object> result = orphanNodeService.cleanupOldOrphanNodes(projectId, 7);

                if (Boolean.TRUE.equals(result.get("success"))) {
                    int deleted = (int) result.getOrDefault("deletedCount", 0);
                    totalDeleted += deleted;
                    log.info("项目[{}]{}清理完成：{}", projectId, projectName, result.get("message"));
                } else {
                    log.error("项目[{}]{}清理失败：{}", projectId, projectName, result.get("message"));
                }
            }

            log.info("孤立节点清理任务完成，共删除{}个节点", totalDeleted);

        } catch (Exception e) {
            log.error("孤立节点清理任务执行异常", e);
            throw e;
        }

        log.info("====== 孤立节点清理任务执行结束 ======");
    }
}