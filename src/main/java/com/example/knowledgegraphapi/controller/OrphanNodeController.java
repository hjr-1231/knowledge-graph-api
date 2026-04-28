package com.example.knowledgegraphapi.controller;

import com.example.knowledgegraphapi.service.MessageProducer;
import com.example.knowledgegraphapi.service.OrphanNodeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orphan")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class OrphanNodeController {

    @Autowired
    private OrphanNodeService orphanNodeService;

    @Autowired
    private MessageProducer messageProducer;

    /**
     * 异步触发孤立节点扫描
     */
    @PostMapping("/scan")
    public Map<String, Object> scanOrphanNodes(@RequestParam(value = "projectId", required = false) String projectId) {
        messageProducer.sendOrphanScan(projectId);
        return Map.of("success", true, "message", "孤立节点扫描任务已提交，后台处理中");
    }

    /**
     * 获取孤立节点列表
     */
    @GetMapping("/list")
    public List<Map<String, Object>> getOrphanNodes(@RequestParam("projectId") String projectId) {
        return orphanNodeService.getOrphanNodes(projectId);
    }

    /**
     * 获取孤立节点统计
     */
    @GetMapping("/stats")
    public Map<String, Object> getOrphanNodeStats(@RequestParam("projectId") String projectId) {
        return orphanNodeService.getOrphanNodeStats(projectId);
    }

    /**
     * 恢复孤立节点
     */
    @PostMapping("/restore")
    public Map<String, Object> restoreOrphanNode(
            @RequestParam("nodeId") String nodeId,
            @RequestParam("projectId") String projectId) {
        return orphanNodeService.restoreOrphanNode(nodeId, projectId);
    }

    /**
     * 手动清理长期孤立节点
     */
    @PostMapping("/cleanup")
    public Map<String, Object> cleanupOrphanNodes(
            @RequestParam("projectId") String projectId,
            @RequestParam(value = "days", defaultValue = "7") int days) {
        return orphanNodeService.cleanupOldOrphanNodes(projectId, days);
    }
}