package com.example.knowledgegraphapi.service;

import com.example.knowledgegraphapi.entity.NodeDocument;
import com.example.knowledgegraphapi.repository.NodeSearchRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class NodeSearchService {

    @Autowired
    private NodeSearchRepository nodeSearchRepository;

    @Autowired
    private MetricsService metricsService;

    /**
     * 同步节点到 ES（增改时调用）
     */
    public void syncNode(String nodeId, String name, String projectId, Integer level) {
        try {
            NodeDocument doc = new NodeDocument(nodeId, name, projectId, level);
            nodeSearchRepository.save(doc);
            log.info("节点同步到ES：nodeId={}，name={}", nodeId, name);
        } catch (Exception e) {
            log.error("同步节点到ES失败：{}", e.getMessage(), e);
        }
    }

    /**
     * 从 ES 删除节点
     */
    public void deleteNode(String nodeId) {
        try {
            nodeSearchRepository.deleteById(nodeId);
            log.info("节点从ES删除：nodeId={}", nodeId);
        } catch (Exception e) {
            log.error("从ES删除节点失败：{}", e.getMessage(), e);
        }
    }

    /**
     * 全文搜索节点
     */
    public List<Map<String, Object>> searchNodes(String projectId, String keyword) {
        List<NodeDocument> docs = nodeSearchRepository.findByProjectIdAndNameContaining(projectId, keyword);
        List<Map<String, Object>> results = new ArrayList<>();


        for (NodeDocument doc : docs) {
            Map<String, Object> map = new HashMap<>();
            map.put("id", doc.getNodeId());
            map.put("name", doc.getName());
            map.put("level", doc.getLevel());
            results.add(map);
        }

        log.info("ES搜索：projectId={}，keyword={}，命中{}条", projectId, keyword, results.size());
        return results;
    }

    /**
     * 重建整个项目的索引（数据修复时用）
     */
    public void rebuildIndex(String projectId, List<Map<String, Object>> nodes) {
        // 先删旧数据
        List<NodeDocument> oldDocs = nodeSearchRepository.findByProjectId(projectId);
        nodeSearchRepository.deleteAll(oldDocs);

        // 批量写入新数据
        List<NodeDocument> docs = new ArrayList<>();
        for (Map<String, Object> node : nodes) {
            String nodeId = (String) node.get("id");
            String name = (String) node.get("name");
            Integer level = (Integer) node.get("level");
            docs.add(new NodeDocument(nodeId, name, projectId, level));
        }
        nodeSearchRepository.saveAll(docs);

        log.info("索引重建完成：projectId={}，节点数={}", projectId, docs.size());
    }
}