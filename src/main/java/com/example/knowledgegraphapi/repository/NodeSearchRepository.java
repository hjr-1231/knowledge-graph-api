package com.example.knowledgegraphapi.repository;

import com.example.knowledgegraphapi.entity.NodeDocument;
import org.springframework.data.elasticsearch.annotations.Query;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

import java.util.List;

public interface NodeSearchRepository extends ElasticsearchRepository<NodeDocument, String> {

    // 按项目查所有节点
    List<NodeDocument> findByProjectId(String projectId);

    // 全文搜索（name 包含关键词）
    List<NodeDocument> findByProjectIdAndNameContaining(String projectId, String keyword);

    // 自定义高亮查询
    @Query("{\"bool\": {\"must\": [{\"match\": {\"name\": \"?0\"}}], \"filter\": [{\"term\": {\"projectId\": \"?1\"}}]}}")
    List<NodeDocument> searchByNameAndProjectId(String keyword, String projectId);
}