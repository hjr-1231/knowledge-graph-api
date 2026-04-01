package com.example.knowledgegraphapi.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class NodeService {

    @Autowired
    private ProjectService projectService;

    @Autowired
    private GraphService graphService;

    @Autowired
    private Environment env;

    // 模拟节点ID生成器
    private static final AtomicLong mockNodeId = new AtomicLong(100);

    // 添加节点
    public Map<String, Object> addNode(String name, String projectId) {
        Map<String, Object> result = new HashMap<>();

        // 检查节点名称是否已存在
        if (graphService.isNodeNameExists(name, projectId)) {
            result.put("success", false);
            result.put("message", "节点名称已存在");
            return result;
        }

        // 使用内存存储
        String nodeId = graphService.addNodeToMockData(name, projectId);
        if (nodeId == null) {
            result.put("success", false);
            result.put("message", "节点添加失败");
            return result;
        }
        result.put("id", nodeId); // 使用实际生成的节点ID
        result.put("name", name);
        result.put("success", true);
        result.put("message", "节点添加成功（模拟数据）");
        projectService.updateNodeCount(projectId);

        return result;
    }

    // 删除节点
    public Map<String, Object> deleteNode(String id, String projectId) {
        Map<String, Object> result = new HashMap<>();

        // 从内存中删除
        graphService.deleteNodeFromMockData(id, projectId);
        result.put("success", true);
        result.put("message", "节点删除成功（模拟数据）");

        return result;
    }
    
    // 重载方法，保持向后兼容
    public Map<String, Object> deleteNode(String id) {
        return deleteNode(id, null);
    }
    
    // 修改节点
    public Map<String, Object> updateNode(String id, String name, String projectId) {
        Map<String, Object> result = new HashMap<>();

        // 检查节点名称是否已存在
        if (graphService.isNodeNameExists(name, projectId)) {
            result.put("success", false);
            result.put("message", "节点名称已存在");
            return result;
        }

        // 从内存中修改
        graphService.updateNodeFromMockData(id, name, projectId);
        result.put("success", true);
        result.put("message", "节点修改成功（模拟数据）");

        return result;
    }
}