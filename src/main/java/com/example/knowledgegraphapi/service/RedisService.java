package com.example.knowledgegraphapi.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class RedisService {

    // 缓存统计字段
    private AtomicLong cacheHits = new AtomicLong(0);
    private AtomicLong cacheMisses = new AtomicLong(0);

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private MetricsService metricsService;

    /**
     * 存储数据到Redis
     * @param key 键
     * @param value 值
     */
    public void set(String key, Object value) {
        redisTemplate.opsForValue().set(key, value);
    }

    /**
     * 存储数据到Redis并设置过期时间
     * @param key 键
     * @param value 值
     * @param expire 过期时间（秒）
     */
    public void setWithExpire(String key, Object value, long expire) {
        redisTemplate.opsForValue().set(key, value, expire, TimeUnit.SECONDS);
    }

    /**
     * 从Redis获取数据（带Micrometer指标埋点）
     * @param key 键
     * @return 值
     */
    public Object get(String key) {
        io.micrometer.core.instrument.Timer.Sample sample = metricsService.startCacheTimer();
        Object value = redisTemplate.opsForValue().get(key);
        if (value != null) {
            cacheHits.incrementAndGet();
            metricsService.recordCacheHit();
        } else {
            cacheMisses.incrementAndGet();
            metricsService.recordCacheMiss();
        }
        metricsService.stopCacheTimer(sample);
        return value;
    }

    /**
     * 获取缓存统计信息
     * @return 缓存统计数据
     */
    public Map<String, Long> getCacheStats() {
        Map<String, Long> stats = new HashMap<>();
        stats.put("hits", cacheHits.get());
        stats.put("misses", cacheMisses.get());
        long total = cacheHits.get() + cacheMisses.get();
        stats.put("hitRate", total > 0 ? Math.round((double) cacheHits.get() / total * 100) : 0);
        return stats;
    }

    /**
     * 获取Redis内存使用情况
     * @return 内存使用信息
     */
    public Map<String, Object> getMemoryInfo() {
        return (Map<String, Object>) redisTemplate.execute(
                (RedisCallback<Object>) connection -> {
                    try {
                        return connection.info("memory");
                    } catch (Exception e) {
                        return new HashMap<>();
                    }
                }
        );
    }

    /**
     * 缓存预热
     * @param key 键
     * @param value 值
     * @param expire 过期时间（秒）
     */
    public void preheatCache(String key, Object value, long expire) {
        setWithExpire(key, value, expire);
        System.out.println("【RedisService】缓存预热: " + key);
    }

    /**
     * 定期清理过期缓存
     */
    public void cleanExpiredCache() {
        // Redis会自动清理过期键，这里可以添加自定义清理逻辑
        System.out.println("【RedisService】清理过期缓存");
    }

    /**
     * 存储加密数据
     * @param key 键
     * @param value 值
     * @param secret 密钥
     */
    public void setEncrypted(String key, String value, String secret) {
        String encryptedValue = encrypt(value, secret);
        set(key, encryptedValue);
    }

    /**
     * 获取加密数据
     * @param key 键
     * @param secret 密钥
     * @return 解密后的值
     */
    public String getEncrypted(String key, String secret) {
        Object value = get(key);
        if (value != null) {
            return decrypt(value.toString(), secret);
        }
        return null;
    }

    /**
     * 简单的加密方法
     * @param value 原始值
     * @param secret 密钥
     * @return 加密后的值
     */
    private String encrypt(String value, String secret) {
        // 实际生产环境应使用更安全的加密算法
        // 这里使用简单的异或加密作为示例
        StringBuilder encrypted = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            char keyChar = secret.charAt(i % secret.length());
            encrypted.append((char) (c ^ keyChar));
        }
        return encrypted.toString();
    }

    /**
     * 简单的解密方法
     * @param value 加密值
     * @param secret 密钥
     * @return 解密后的值
     */
    private String decrypt(String value, String secret) {
        // 实际生产环境应使用更安全的加密算法
        // 这里使用简单的异或解密作为示例
        StringBuilder decrypted = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            char keyChar = secret.charAt(i % secret.length());
            decrypted.append((char) (c ^ keyChar));
        }
        return decrypted.toString();
    }

    /**
     * 定期备份Redis数据
     * @param backupPath 备份路径
     */
    public void backupData(String backupPath) {
        // 实现数据备份逻辑
        System.out.println("【RedisService】备份Redis数据到: " + backupPath);
    }

    /**
     * 删除Redis中的数据
     * @param key 键
     */
    public void delete(String key) {
        redisTemplate.delete(key);
    }

    /**
     * 批量删除Redis中的数据
     * @param keys 键列表
     */
    public void delete(List<String> keys) {
        redisTemplate.delete(keys);
    }

    /**
     * 设置过期时间
     * @param key 键
     * @param expire 过期时间（秒）
     */
    public void setExpire(String key, long expire) {
        redisTemplate.expire(key, expire, TimeUnit.SECONDS);
    }

    /**
     * 异步存储数据到Redis
     * @param key 键
     * @param value 值
     */
    public void setAsync(String key, Object value) {
        new Thread(() -> {
            redisTemplate.opsForValue().set(key, value);
        }).start();
    }

    /**
     * 批量存储数据到Redis
     * @param keyValueMap 键值对
     */
    public void multiSet(Map<String, Object> keyValueMap) {
        redisTemplate.opsForValue().multiSet(keyValueMap);
    }

    /**
     * 执行Redis管道操作
     * @param callback 回调函数
     * @return 结果列表
     */
    public List<Object> executePipeline(RedisCallback<Object> callback) {
        return redisTemplate.executePipelined(callback);
    }

    /**
     * 执行Lua脚本
     * @param script Lua脚本
     * @param keys 键列表
     * @param args 参数列表
     * @return 执行结果
     */
    public Object executeScript(String script, List<String> keys, Object... args) {
        RedisScript<Object> redisScript = RedisScript.of(script, Object.class);
        return redisTemplate.execute(redisScript, keys, args);
    }

    /**
     * 存储Hash数据
     * @param key 键
     * @param hashKey Hash键
     * @param value 值
     */
    public void putHash(String key, String hashKey, Object value) {
        redisTemplate.opsForHash().put(key, hashKey, value);
    }

    /**
     * 获取Hash数据
     * @param key 键
     * @param hashKey Hash键
     * @return 值
     */
    public Object getHash(String key, String hashKey) {
        return redisTemplate.opsForHash().get(key, hashKey);
    }

    /**
     * 获取所有Hash数据
     * @param key 键
     * @return Hash数据
     */
    public Map<Object, Object> getHashAll(String key) {
        return redisTemplate.opsForHash().entries(key);
    }

    /**
     * 添加Sorted Set数据
     * @param key 键
     * @param score 分数
     * @param value 值
     */
    public void addSortedSet(String key, double score, Object value) {
        redisTemplate.opsForZSet().add(key, value, score);
    }

    /**
     * 获取Sorted Set范围数据
     * @param key 键
     * @param start 起始位置
     * @param end 结束位置
     * @return 数据集合
     */
    public Set<Object> getSortedSetRange(String key, long start, long end) {
        return redisTemplate.opsForZSet().range(key, start, end);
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
     * @return 移除的元素
     */
    public String lpop(String key) {
        Object value = redisTemplate.opsForList().leftPop(key);
        return value != null ? value.toString() : null;
    }

    /**
     * 截取列表指定范围的元素
     * @param key 键
     * @param start 起始位置
     * @param end 结束位置
     */
    public void ltrim(String key, long start, long end) {
        redisTemplate.opsForList().trim(key, start, end);
    }
}