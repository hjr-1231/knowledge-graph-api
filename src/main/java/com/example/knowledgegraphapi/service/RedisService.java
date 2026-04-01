package com.example.knowledgegraphapi.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Service
public class RedisService {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * 设置缓存
     * @param key 键
     * @param value 值
     * @param timeout 过期时间
     * @param unit 时间单位
     */
    public void set(String key, Object value, long timeout, TimeUnit unit) {
        redisTemplate.opsForValue().set(key, value, timeout, unit);
    }

    /**
     * 设置缓存（无过期时间）
     * @param key 键
     * @param value 值
     */
    public void set(String key, Object value) {
        redisTemplate.opsForValue().set(key, value);
    }

    /**
     * 异步设置缓存
     * @param key 键
     * @param value 值
     * @param timeout 过期时间
     * @param unit 时间单位
     * @return CompletableFuture
     */
    public CompletableFuture<Void> setAsync(String key, Object value, long timeout, TimeUnit unit) {
        return CompletableFuture.runAsync(() -> {
            redisTemplate.opsForValue().set(key, value, timeout, unit);
        });
    }

    /**
     * 获取缓存
     * @param key 键
     * @return 值
     */
    public Object get(String key) {
        return redisTemplate.opsForValue().get(key);
    }

    /**
     * 批量获取缓存
     * @param keys 键列表
     * @return 值列表
     */
    public List<Object> multiGet(Collection<String> keys) {
        return redisTemplate.opsForValue().multiGet(keys);
    }

    /**
     * 批量设置缓存
     * @param map 键值对
     * @param timeout 过期时间
     * @param unit 时间单位
     */
    public void multiSet(Map<String, Object> map, long timeout, TimeUnit unit) {
        redisTemplate.opsForValue().multiSet(map);
        // 批量设置过期时间
        for (String key : map.keySet()) {
            redisTemplate.expire(key, timeout, unit);
        }
    }

    /**
     * 删除缓存
     * @param key 键
     * @return 是否删除成功
     */
    public Boolean delete(String key) {
        return redisTemplate.delete(key);
    }

    /**
     * 批量删除缓存
     * @param keys 键列表
     * @return 删除的键数量
     */
    public Long delete(Collection<String> keys) {
        return redisTemplate.delete(keys);
    }

    /**
     * 从列表左侧添加元素
     * @param key 键
     * @param value 值
     * @return 添加后列表的长度
     */
    public Long lpush(String key, Object value) {
        return redisTemplate.opsForList().leftPush(key, value);
    }

    /**
     * 从列表左侧获取并移除元素
     * @param key 键
     * @return 被移除的元素
     */
    public String lpop(String key) {
        Object result = redisTemplate.opsForList().leftPop(key);
        return result != null ? result.toString() : null;
    }

    /**
     * 从列表右侧获取并移除元素
     * @param key 键
     * @return 被移除的元素
     */
    public String rpop(String key) {
        Object result = redisTemplate.opsForList().rightPop(key);
        return result != null ? result.toString() : null;
    }

    /**
     * 修剪列表，只保留指定范围的元素
     * @param key 键
     * @param start 开始索引
     * @param end 结束索引
     */
    public void ltrim(String key, long start, long end) {
        redisTemplate.opsForList().trim(key, start, end);
    }

    /**
     * 设置缓存过期时间
     * @param key 键
     * @param seconds 过期时间（秒）
     */
    public void setExpire(String key, int seconds) {
        redisTemplate.expire(key, seconds, java.util.concurrent.TimeUnit.SECONDS);
    }

    /**
     * 检查键是否存在
     * @param key 键
     * @return 是否存在
     */
    public Boolean hasKey(String key) {
        return redisTemplate.hasKey(key);
    }

    /**
     * 设置过期时间
     * @param key 键
     * @param timeout 过期时间
     * @param unit 时间单位
     * @return 是否设置成功
     */
    public Boolean expire(String key, long timeout, TimeUnit unit) {
        return redisTemplate.expire(key, timeout, unit);
    }

    /**
     * 获取过期时间
     * @param key 键
     * @param unit 时间单位
     * @return 过期时间
     */
    public Long getExpire(String key, TimeUnit unit) {
        return redisTemplate.getExpire(key, unit);
    }

    /**
     * 使用Pipeline批量执行命令
     * @param callback Redis回调
     * @return 执行结果列表
     */
    public List<Object> executePipeline(RedisCallback<?> callback) {
        return redisTemplate.executePipelined(callback);
    }

    /**
     * 缓存预热
     * @param key 键
     * @param value 值
     * @param timeout 过期时间
     * @param unit 时间单位
     */
    public void warmupCache(String key, Object value, long timeout, TimeUnit unit) {
        set(key, value, timeout, unit);
    }
}