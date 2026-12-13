package com.carselling.oldcar.security.jwt;

import com.carselling.oldcar.model.User;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

import java.time.ZoneId;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * JWT Token Provider with comprehensive token management
 * Supports both access and refresh tokens with enhanced user details
 */
@Component
@Slf4j
public class JwtTokenProvider {

    @Value("${app.jwt.secret:defaultSecretKeyForDevelopmentOnlyDoNotUseInProduction1234567890}")
    private String jwtSecret;

    @Value("${app.jwt.access-token-expiration-ms:2592000000}")
    private long jwtExpirationMs;

    @Value("${app.jwt.refresh-token-expiration-ms:5184000000}")
    private long refreshTokenExpirationMs;

    public long getJwtExpirationMs() {
        return jwtExpirationMs;
    }

    public long getRefreshTokenExpirationMs() {
        return refreshTokenExpirationMs;
    }

    private javax.crypto.SecretKey key;

    private final Map<String, Long> blacklistedTokens = new ConcurrentHashMap<>();

    private static final String BLACKLIST_KEY_PREFIX = "jwt:blacklist:";

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    @PostConstruct
    public void init() {
        try {
            if (jwtSecret == null || jwtSecret.trim().isEmpty()) {
                log.error("JWT_SECRET is not configured in application properties or environment variables.");
                throw new IllegalStateException(
                        "JWT_SECRET configuration is missing. Application cannot start securely.");
            }

            byte[] keyBytes;
            try {
                keyBytes = java.util.Base64.getDecoder().decode(jwtSecret);
                log.info("JWT secret decoded from base64");
            } catch (IllegalArgumentException e) {
                keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
                log.info(
                        "JWT secret is not base64 encoded. Using raw secret bytes; for best security, configure JWT_SECRET as a base64-encoded key.");
            }

            // Ensure key is at least 256 bits for HS256
            if (keyBytes.length < 32) {
                throw new IllegalArgumentException(
                        "JWT secret must be at least 256 bits (32 bytes) long. " +
                                "Current length: " + keyBytes.length + " bytes. " +
                                "Generate a secure key using: openssl rand -hex 32");
            }

            this.key = Keys.hmacShaKeyFor(keyBytes);
            log.info("JWT key initialized successfully with {}-bit key", keyBytes.length * 8);
        } catch (Exception e) {
            log.error("Failed to initialize JWT key", e);
            throw new RuntimeException("JWT key initialization failed: " + e.getMessage(), e);
        }
    }

    /**
     * Generate comprehensive access token with user details
     */
    public String generateAccessToken(User user) {
        return generateToken(user, jwtExpirationMs);
    }

    /**
     * Generate minimal refresh token for security
     */
    public String generateRefreshToken(User user) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        claims.put("username", user.getUsername()); // Add username to refresh token as well
        claims.put("tokenType", "refresh");

        return Jwts.builder()
                .claims(claims)
                .subject(user.getUsername())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + refreshTokenExpirationMs))
                .id(UUID.randomUUID().toString()) // Add jti for uniqueness
                .signWith(key)
                .compact();
    }

    /**
     * Generate token with comprehensive user details
     */
    private String generateToken(User user, long expirationMs) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", user.getId());
        claims.put("username", user.getUsername()); // Add username as a separate claim
        claims.put("email", user.getEmail());
        claims.put("role", user.getRole().name());
        claims.put("location", user.getLocation());
        // Verification flags exposed for downstream services (and optionally frontend)
        claims.put("emailVerified", Boolean.TRUE.equals(user.getIsEmailVerified()));
        claims.put("verifiedDealer", Boolean.TRUE.equals(user.isDealerVerified()));
        claims.put("roles", getUserPermissions(user));
        claims.put("tokenType", "access");
        claims.put("createdAt",
                user.getCreatedAt() != null
                        ? user.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : 0L);

        return Jwts.builder()
                .claims(claims)
                .subject(user.getUsername())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationMs))
                .id(UUID.randomUUID().toString()) // Add jti for access tokens as well
                .signWith(key)
                .compact();
    }

    /**
     * Get user permissions based on role
     */
    private List<String> getUserPermissions(User user) {
        return switch (user.getRole()) {
            case ADMIN -> List.of("ROLE_ADMIN", "car:read", "car:create", "car:update:any",
                    "car:delete:any", "car:feature", "user:manage", "analytics:view");
            case DEALER -> List.of("ROLE_DEALER", "car:read", "car:create", "car:update:own",
                    "car:delete:own", "car:feature", "analytics:view");
            case USER -> List.of("ROLE_USER", "car:read", "car:create", "car:update:own", "car:delete:own");
            case ANONYMOUS -> List.of("ROLE_ANONYMOUS");
        };
    }

    /**
     * Extract username from token
     */
    public String getUsernameFromToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            log.warn("Attempted to extract username from null or empty token");
            return null;
        }

        try {
            Claims claims = Jwts.parser()
                    .verifyWith((javax.crypto.SecretKey) key) // strict casting for binding
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            // First try to get from explicit username claim, then fall back to subject
            String username = (String) claims.get("username");
            if (username != null) {
                return username;
            }
            return claims.getSubject();
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Failed to extract username from token: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Extract user ID from token
     */
    public Long getUserIdFromToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            log.warn("Attempted to extract user ID from null or empty token");
            return null;
        }

        try {
            Claims claims = Jwts.parser()
                    .verifyWith((javax.crypto.SecretKey) key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Object userId = claims.get("userId");
            if (userId instanceof Integer) {
                return ((Integer) userId).longValue();
            } else if (userId instanceof Long) {
                return (Long) userId;
            }
            return null;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Failed to extract user ID from token: {}", e.getMessage());
            return null;
        }
    }

    public void blacklistToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            return;
        }

        long ttlSeconds = Math.max(getTimeToExpiration(token), 1L);
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(
                        BLACKLIST_KEY_PREFIX + token,
                        "1",
                        java.time.Duration.ofSeconds(ttlSeconds));
                return;
            } catch (Exception e) {
                log.debug("Redis blacklist unavailable, falling back to local map: {}", e.getMessage());
            }
        }

        long expiresAtMillis = System.currentTimeMillis() + ttlSeconds * 1000L;
        blacklistedTokens.put(token, expiresAtMillis);
    }

    public boolean isTokenBlacklisted(String token) {
        if (token == null) {
            return false;
        }

        if (redisTemplate != null) {
            try {
                if (Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_KEY_PREFIX + token))) {
                    return true;
                }
            } catch (Exception e) {
                log.debug("Redis blacklist lookup unavailable, checking local map: {}", e.getMessage());
            }
        }

        Long expiresAtMillis = blacklistedTokens.get(token);
        if (expiresAtMillis == null) {
            return false;
        }

        long now = System.currentTimeMillis();
        if (expiresAtMillis <= now) {
            blacklistedTokens.remove(token);
            return false;
        }

        return true;
    }

    @Scheduled(fixedRate = 300_000L)
    public void purgeExpiredBlacklistedTokens() {
        long now = System.currentTimeMillis();
        blacklistedTokens.entrySet().removeIf(entry -> entry.getValue() <= now);
    }

    /**
     * Extract token type
     */
    public String getTokenType(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith((javax.crypto.SecretKey) key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return (String) claims.get("tokenType");
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Failed to extract token type from token: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Check if token is access token
     */
    public boolean isAccessToken(String token) {
        return "access".equals(getTokenType(token));
    }

    /**
     * Check if token is refresh token
     */
    public boolean isRefreshToken(String token) {
        return "refresh".equals(getTokenType(token));
    }

    /**
     * Validate token
     */
    public boolean validateToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            log.warn("Token validation failed: token is null or empty");
            return false;
        }

        try {
            Jwts.parser()
                    .verifyWith((javax.crypto.SecretKey) key)
                    .clockSkewSeconds(60) // Allow 60 seconds of skew for device time differences
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (MalformedJwtException e) {
            log.error("Invalid JWT token format", e);
        } catch (ExpiredJwtException e) {
            // Log with less severity if it's just expired, but maybe useful for debug
            log.info("Expired JWT token: {}", e.getMessage());
        } catch (UnsupportedJwtException e) {
            log.error("Unsupported JWT token", e);
        } catch (IllegalArgumentException e) {
            log.error("JWT token compact of handler are invalid", e);
        } catch (JwtException e) {
            log.warn("JWT token validation failed: {}", e.getMessage());
        }
        return false;
    }

    /**
     * Validate access token specifically
     */
    public boolean validateAccessToken(String token) {
        return validateToken(token) && isAccessToken(token);
    }

    /**
     * Get token expiration date
     */
    public Date getExpirationDateFromToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith((javax.crypto.SecretKey) key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return claims.getExpiration();
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Failed to extract expiration date from token: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Get remaining time until token expires (in seconds)
     */
    public long getTimeToExpiration(String token) {
        Date expiration = getExpirationDateFromToken(token);
        if (expiration == null) {
            return 0;
        }
        long timeToExpire = (expiration.getTime() - System.currentTimeMillis()) / 1000;
        return Math.max(0, timeToExpire);
    }

    @SuppressWarnings("unchecked")
    public List<String> getAuthoritiesFromToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith((javax.crypto.SecretKey) key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Object roles = claims.get("roles");
            if (roles instanceof List) {
                return (List<String>) roles;
            }

            // Fallback to role-based authorities
            String role = (String) claims.get("role");
            if (role != null) {
                return List.of("ROLE_" + role);
            }

            return List.of();
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Failed to extract authorities from token: {}", e.getMessage());
            return List.of();
        }
    }
}
