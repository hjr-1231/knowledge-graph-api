package com.example.knowledgegraphapi.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;

@Component
public class JwtUtil {

    // 密钥（必须 >=32 位）
    private final String secret = "your-secret-key-change-this-in-production-123456";
    // 过期时间 24小时
    private final long expiration = 86400000;

    // 生成安全密钥（新版 JJWT 必须这么写）
    private Key getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 生成JWT token
     */
    public String generateToken(String username) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);

        return Jwts.builder()
                .setSubject(username)
                .setIssuedAt(now)
                .setExpiration(expiryDate)
                .signWith(getSigningKey())  // 新版写法
                .compact();
    }

    /**
     * 验证token
     */
    public Claims verifyToken(String token) throws Exception {
        return Jwts.parser()
                .setSigningKey(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 从token提取用户名
     */
    public String extractUsername(String token) throws Exception {
        Claims claims = verifyToken(token);
        return claims.getSubject();
    }
}