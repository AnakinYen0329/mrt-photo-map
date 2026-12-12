package com.yensf.mrtmap.cache;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Set;

/**
 * Redis 快取，全部操作都包 try/catch：Redis 連不上或沒裝時回傳 null / 不做事，
 * 上層直接查資料庫，API 不會因此掛掉（降級）。
 * 快取內容：熱門車站清單（stations:all）、動態牆分頁（feed:page:{page}:size:{size}）、
 * 讚數（post:{id}:likes）、評分平均分（post:{id}:ratingAvg）與評分人數（post:{id}:ratingCount），TTL 預設 300 秒。
 */
@Component
public class CacheService {

    private final StringRedisTemplate redisTemplate;
    private final Duration ttl;

    public CacheService(ObjectProvider<StringRedisTemplate> redisTemplate,
                        @Value("${app.cache.ttl-seconds:300}") long ttlSeconds) {
        this.redisTemplate = redisTemplate.getIfAvailable();
        this.ttl = Duration.ofSeconds(ttlSeconds);
    }

    public String get(String key) {
        if (redisTemplate == null) {
            return null;
        }
        try {
            return redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            return null;
        }
    }

    public void put(String key, String value) {
        if (redisTemplate == null) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(key, value, ttl);
        } catch (Exception ignored) {
            // Redis 壞了就當作沒快取，繼續走資料庫。
        }
    }

    public Long getLong(String key) {
        String value = get(key);
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public void putLong(String key, long value) {
        put(key, Long.toString(value));
    }

    public Double getDouble(String key) {
        String value = get(key);
        if (value == null) {
            return null;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public void putDouble(String key, double value) {
        put(key, Double.toString(value));
    }

    public void evict(String key) {
        if (redisTemplate == null) {
            return;
        }
        try {
            redisTemplate.delete(key);
        } catch (Exception ignored) {
        }
    }

    /** 刪除指定前綴的所有快取，例如 feed:*；Redis 壞了就跳過。 */
    public void evictPattern(String prefix) {
        if (redisTemplate == null) {
            return;
        }
        try {
            Set<String> keys = redisTemplate.keys(prefix + "*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (Exception ignored) {
        }
    }

    /** 讚數或評分變動時，清掉該貼文的統計快取與動態牆快取。 */
    public void invalidatePost(long postId) {
        evict("post:" + postId + ":likes");
        evict("post:" + postId + ":ratingAvg");
        evict("post:" + postId + ":ratingCount");
        evictPattern("feed:");
    }
}
