package com.example.knowledgegraphapi.controller;

import com.example.knowledgegraphapi.service.OperationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/operation")
public class OperationController {

    @Autowired
    private OperationService operationService;

    /**
     * 撤销操作
     * @param projectId 项目ID
     * @return 撤销结果
     */
    @PostMapping("/undo")
    public Map<String, Object> undo(@RequestParam String projectId) {
        return operationService.undo(projectId);
    }

    /**
     * 重做操作
     * @param projectId 项目ID
     * @return 重做结果
     */
    @PostMapping("/redo")
    public Map<String, Object> redo(@RequestParam String projectId) {
        return operationService.redo(projectId);
    }

    /**
     * 清空操作历史
     * @param projectId 项目ID
     * @return 清空结果
     */
    @PostMapping("/clear-history")
    public Map<String, Object> clearHistory(@RequestParam String projectId) {
        operationService.clearHistory(projectId);
        return Map.of("success", true, "message", "操作历史已清空");
    }
}