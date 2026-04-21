package com.example.knowledgegraphapi.service;

/**
 * 缓存键管理类，集中管理所有Redis缓存键
 */

public class CacheKeyManager {
    
    // 缓存键前缀
    public static final String GRAPH_DATA_PREFIX = "graph:data:";
    public static final String NODE_CACHE_PREFIX = "graph:node:";
    public static final String EDGE_CACHE_PREFIX = "graph:edge:";
    public static final String NODE_LIST_PREFIX = "graph:nodes:";
    public static final String EDGE_LIST_PREFIX = "graph:edges:";
    public static final String CAPTCHA_PREFIX = "captcha:";
    public static final String VERIFICATION_PREFIX = "verification:";
    
    // 缓存过期时间（秒）
    public static final int GRAPH_DATA_EXPIRY_SECONDS = 3600; // 1小时 - 热点数据
    public static final int NODE_CACHE_EXPIRY_SECONDS = 1800; // 30分钟 - 中频数据
    public static final int EDGE_CACHE_EXPIRY_SECONDS = 1800; // 30分钟 - 中频数据
    public static final int CAPTCHA_EXPIRY_SECONDS = 300; // 5分钟 - 临时数据
    public static final int VERIFICATION_EXPIRY_SECONDS = 600; // 10分钟 - 临时数据
    
    /**
     * 生成图谱数据缓存键
     * @param projectId 项目ID
     * @return 缓存键
     */
    public static String getGraphDataKey(String projectId) {
        return GRAPH_DATA_PREFIX + projectId;
    }
    
    /**
     * 生成节点缓存键
     * @param projectId 项目ID
     * @param nodeId 节点ID
     * @return 缓存键
     */
    public static String getNodeCacheKey(String projectId, String nodeId) {
        return NODE_CACHE_PREFIX + projectId + ":" + nodeId;
    }
    
    /**
     * 生成边缓存键
     * @param projectId 项目ID
     * @param edgeId 边ID
     * @return 缓存键
     */
    public static String getEdgeCacheKey(String projectId, String edgeId) {
        return EDGE_CACHE_PREFIX + projectId + ":" + edgeId;
    }
    
    /**
     * 生成节点列表缓存键
     * @param projectId 项目ID
     * @return 缓存键
     */
    public static String getNodeListKey(String projectId) {
        return NODE_LIST_PREFIX + projectId;
    }
    
    /**
     * 生成边列表缓存键
     * @param projectId 项目ID
     * @return 缓存键
     */
    public static String getEdgeListKey(String projectId) {
        return EDGE_LIST_PREFIX + projectId;
    }
    
    /**
     * 生成验证码缓存键
     * @param captchaId 验证码ID
     * @return 缓存键
     */
    public static String getCaptchaKey(String captchaId) {
        return CAPTCHA_PREFIX + captchaId;
    }
    
    /**
     * 生成手机验证码缓存键
     * @param username 用户名
     * @return 缓存键
     */
    public static String getVerificationKey(String username) {
        return VERIFICATION_PREFIX + username;
    }
    
    /**
     * 生成操作历史缓存键
     * @param projectId 项目ID
     * @return 缓存键
     */
    public static String getOperationHistoryKey(String projectId) {
        return "operation:history:" + projectId;
    }
    
    /**
     * 生成重做历史缓存键
     * @param projectId 项目ID
     * @return 缓存键
     */
    public static String getOperationRedoKey(String projectId) {
        return "operation:redo:" + projectId;
    }
    
    /**
     * 生成项目相关的所有缓存键
     * @param projectId 项目ID
     * @return 缓存键列表
     */
    public static java.util.List<String> getProjectCacheKeys(String projectId) {
        java.util.List<String> keys = new java.util.ArrayList<>();
        keys.add(getGraphDataKey(projectId));
        keys.add(getNodeListKey(projectId));
        keys.add(getEdgeListKey(projectId));
        keys.add(getOperationHistoryKey(projectId));
        keys.add(getOperationRedoKey(projectId));
        return keys;
    }
}