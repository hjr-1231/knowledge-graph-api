package com.example.knowledgegraphapi.controller;

import com.example.knowledgegraphapi.service.GraphService;
import com.example.knowledgegraphapi.service.NodeService;
import com.example.knowledgegraphapi.service.RelationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class GraphController {

    @Autowired
    private GraphService graphService;

    @Autowired
    private NodeService nodeService;

    @Autowired
    private RelationService relationService;

    // 测试接口
    @GetMapping("/test")
    public String testConnection() {
        return "服务运行正常！后端端口：8080 | 前端端口：5173";
    }

    // 完整返回所有节点+边+关系，不丢任何数据
    @GetMapping("/graph")
    public Map<String, List<Map<String, Object>>> getGraph(@RequestParam(value = "projectId", required = false) String projectId) {
        return graphService.getGraphData(projectId);
    }

    // 添加节点
    @PostMapping("/node")
    public Map<String, Object> addNode(@RequestBody Map<String, Object> nodeData) {
        String name = (String) nodeData.get("name");
        String projectId = (String) nodeData.get("projectId");
        return nodeService.addNode(name, projectId);
    }

    // 添加关系
    @PostMapping("/relation")
    public Map<String, Object> addRelation(@RequestBody Map<String, Object> relationData) {
        String sourceId = (String) relationData.get("source");
        String targetId = (String) relationData.get("target");
        String relation = (String) relationData.get("relation");
        String projectId = (String) relationData.get("projectId");
        return relationService.addRelation(sourceId, targetId, relation, projectId);
    }

    // 删除节点
    @DeleteMapping("/node/{id}")
    public Map<String, Object> deleteNode(@PathVariable String id, @RequestParam(value = "projectId", required = false) String projectId) {
        return nodeService.deleteNode(id, projectId);
    }
    
    // 修改节点
    @PutMapping("/node/{id}")
    public Map<String, Object> updateNode(@PathVariable String id, @RequestBody Map<String, Object> nodeData) {
        String name = (String) nodeData.get("name");
        String projectId = (String) nodeData.get("projectId");
        return nodeService.updateNode(id, name, projectId);
    }

    // 删除关系
    @DeleteMapping("/relation/{id}")
    public Map<String, Object> deleteRelation(@PathVariable String id, @RequestParam(value = "projectId", required = false) String projectId) {
        return relationService.deleteRelation(id, projectId);
    }
}