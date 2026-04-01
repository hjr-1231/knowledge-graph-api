package com.example.knowledgegraphapi.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class RelationService {

    @Autowired
    private GraphService graphService;

    @Autowired
    private Environment env;

    // 添加关系
    public Map<String, Object> addRelation(String sourceId, String targetId, String relation, String projectId) {
        Map<String, Object> result = new HashMap<>();
        
        // 使用内存存储
        graphService.addEdgeToMockData(sourceId, targetId, relation, projectId);
        result.put("success", true);
        result.put("message", "关系添加成功（模拟数据）");
        
        return result;
    }

    // 删除关系
    public Map<String, Object> deleteRelation(String id, String projectId) {
        Map<String, Object> result = new HashMap<>();
        
        // 从内存中删除
        graphService.deleteEdgeFromMockData(id, projectId);
        result.put("success", true);
        result.put("message", "关系删除成功（模拟数据）");
        
        return result;
    }
    
    // 重载方法，保持向后兼容
    public Map<String, Object> deleteRelation(String id) {
        return deleteRelation(id, null);
    }
}