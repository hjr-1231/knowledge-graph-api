package com.example.knowledgegraphapi.controller;

import com.example.knowledgegraphapi.service.GraphService;
import com.example.knowledgegraphapi.service.NodeSearchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/search")
public class SearchController {

    @Autowired
    private NodeSearchService nodeSearchService;

    @Autowired
    private GraphService graphService;

    /**
     * 全文搜索节点
     */
    @GetMapping("/nodes")
    public List<Map<String, Object>> searchNodes(
            @RequestParam String projectId,
            @RequestParam String keyword) {
        return nodeSearchService.searchNodes(projectId, keyword);
    }

    /**
     * 重建项目索引（管理用）
     */
    @PostMapping("/rebuild")
    public Map<String, Object> rebuildIndex(@RequestParam String projectId) {
        Map<String, List<Map<String, Object>>> graphData = graphService.getGraphData(projectId);
        List<Map<String, Object>> nodes = graphData.get("nodes");
        nodeSearchService.rebuildIndex(projectId, nodes);
        return Map.of("success", true, "message", "索引重建完成", "count", nodes.size());
    }
}