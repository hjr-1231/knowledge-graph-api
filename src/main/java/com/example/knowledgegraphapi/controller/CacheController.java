package com.example.knowledgegraphapi.controller;

import com.example.knowledgegraphapi.service.GraphService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/cache")
public class CacheController {

    @Autowired
    private GraphService graphService;

    @GetMapping("/stats")
    public Map<String, Object> getCacheStats() {
        return graphService.getCacheStats();
    }

    @GetMapping("/clear")
    public Map<String, Object> clearCache(@RequestParam String projectId) {
        graphService.clearCache(projectId);
        return Map.of("success", true, "message", "缓存已清除");
    }
}