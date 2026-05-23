package com.example.blog.util;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisUtil {

    private final RedisTemplate<String, Object> redisTemplate;

    // ==================== String ====================

    public void set(String key, Object value) {
        log.debug("Redis SET: key={}, value={}", key, value);
        redisTemplate.opsForValue().set(key, value);
    }

    public void set(String key, Object value, long timeout, TimeUnit unit) {
        log.debug("Redis SET: key={}, value={}, timeout={} {}", key, value, timeout, unit);
        redisTemplate.opsForValue().set(key, value, timeout, unit);
    }

    public Object get(String key) {
        Object value = redisTemplate.opsForValue().get(key);
        log.debug("Redis GET: key={}, value={}", key, value);
        return value;
    }

    @SuppressWarnings("unchecked")
    public <T> T get(String key, Class<T> clazz) {
        Object value = redisTemplate.opsForValue().get(key);
        log.debug("Redis GET: key={}, value={}", key, value);
        if (value == null) return null;
        if (clazz.isInstance(value)) return clazz.cast(value);
        // 处理JSON反序列化后数字类型不匹配的问题
        if (clazz == Long.class && value instanceof Integer) return (T) Long.valueOf((Integer) value);
        if (clazz == Integer.class && value instanceof Long) return (T) Integer.valueOf(((Long) value).intValue());
        if (clazz == String.class) return (T) value.toString();
        return clazz.cast(value);
    }

    public boolean exists(String key) {
        Boolean result = redisTemplate.hasKey(key);
        return result != null && result;
    }

    public void delete(String key) {
        log.debug("Redis DEL: key={}", key);
        redisTemplate.delete(key);
    }

    public void delete(Collection<String> keys) {
        log.debug("Redis DEL: keys={}", keys);
        redisTemplate.delete(keys);
    }

    public void expire(String key, long timeout, TimeUnit unit) {
        log.debug("Redis EXPIRE: key={}, timeout={} {}", key, timeout, unit);
        redisTemplate.expire(key, timeout, unit);
    }

    public long getExpire(String key) {
        Long expire = redisTemplate.getExpire(key);
        return expire != null ? expire : -1;
    }

    // ==================== Hash ====================

    public void hSet(String key, String hashKey, Object value) {
        log.debug("Redis HSET: key={}, hashKey={}, value={}", key, hashKey, value);
        redisTemplate.opsForHash().put(key, hashKey, value);
    }

    public Object hGet(String key, String hashKey) {
        Object value = redisTemplate.opsForHash().get(key, hashKey);
        log.debug("Redis HGET: key={}, hashKey={}, value={}", key, hashKey, value);
        return value;
    }

    public Map<Object, Object> hGetAll(String key) {
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
        log.debug("Redis HGETALL: key={}, size={}", key, entries.size());
        return entries;
    }

    public void hDelete(String key, Object... hashKeys) {
        log.debug("Redis HDEL: key={}, hashKeys={}", key, hashKeys);
        redisTemplate.opsForHash().delete(key, hashKeys);
    }

    // ==================== Set ====================

    public void sAdd(String key, Object... values) {
        log.debug("Redis SADD: key={}, values={}", key, values);
        redisTemplate.opsForSet().add(key, values);
    }

    public Set<Object> sMembers(String key) {
        Set<Object> members = redisTemplate.opsForSet().members(key);
        log.debug("Redis SMEMBERS: key={}, size={}", key, members != null ? members.size() : 0);
        return members;
    }

    public boolean sIsMember(String key, Object value) {
        Boolean member = redisTemplate.opsForSet().isMember(key, value);
        return member != null && member;
    }

    public void sRemove(String key, Object... values) {
        log.debug("Redis SREM: key={}, values={}", key, values);
        redisTemplate.opsForSet().remove(key, values);
    }

    public long sSize(String key) {
        Long size = redisTemplate.opsForSet().size(key);
        return size != null ? size : 0;
    }

    // ==================== Sorted Set ====================

    public void zAdd(String key, Object value, double score) {
        log.debug("Redis ZADD: key={}, value={}, score={}", key, value, score);
        redisTemplate.opsForZSet().add(key, value, score);
    }

    public void zIncrBy(String key, Object value, double delta) {
        log.debug("Redis ZINCRBY: key={}, value={}, delta={}", key, value, delta);
        redisTemplate.opsForZSet().incrementScore(key, value, delta);
    }

    public Set<Object> zReverseRange(String key, long start, long end) {
        Set<Object> values = redisTemplate.opsForZSet().reverseRange(key, start, end);
        log.debug("Redis ZREVRANGE: key={}, start={}, end={}, size={}", key, start, end, values != null ? values.size() : 0);
        return values;
    }

    public double zScore(String key, Object value) {
        Double score = redisTemplate.opsForZSet().score(key, value);
        return score != null ? score : 0;
    }

    // ==================== Increment ====================

    public long incr(String key, long delta) {
        Long result = redisTemplate.opsForValue().increment(key, delta);
        log.debug("Redis INCR: key={}, delta={}, result={}", key, delta, result);
        return result != null ? result : 0;
    }

    // ==================== Keys ====================

    public Set<String> keys(String pattern) {
        Set<String> keys = redisTemplate.keys(pattern);
        log.debug("Redis KEYS: pattern={}, size={}", pattern, keys != null ? keys.size() : 0);
        return keys != null ? keys : Collections.emptySet();
    }
}
