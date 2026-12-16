package com.back.standard.util;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

public class Ut {
    public static class jwt {
        // body 를 payload 에 담고 secret 으로 서명한 JWT 문자열을 만든다
        public static String toString(String secret, int expireSeconds, Map<String, Object> body) {
            Date issuedAt = new Date();
            Date expiration = new Date(issuedAt.getTime() + 1000L * expireSeconds);

            return Jwts.builder()
                    .claims(body)
                    .issuedAt(issuedAt)
                    .expiration(expiration)
                    .signWith(secretKey(secret))
                    .compact();
        }

        // 서명이 맞고 만료되지 않았으며 형식이 올바르면 true
        public static boolean isValid(String secret, String jwtStr) {
            try {
                Jwts.parser()
                        .verifyWith(secretKey(secret))
                        .build()
                        .parseSignedClaims(jwtStr);
            } catch (Exception e) {
                return false;
            }

            return true;
        }

        // 유효한 토큰이면 payload 를 Map 으로, 아니면 null
        public static Map<String, Object> payload(String secret, String jwtStr) {
            try {
                return new LinkedHashMap<>(
                        Jwts.parser()
                                .verifyWith(secretKey(secret))
                                .build()
                                .parseSignedClaims(jwtStr)
                                .getPayload()
                );
            } catch (Exception e) {
                return null;
            }
        }

        private static SecretKey secretKey(String secret) {
            return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        }
    }

    public static class json {
        // 기본은 직접 만든 매퍼라 Spring 없이도(단위 테스트 등) 쓸 수 있다
        // 애플리케이션이 뜨면 AppConfig 가 Spring 이 설정한 매퍼로 바꿔 넣는다 (Ut 는 Spring 을 모른다)
        public static JsonMapper jsonMapper = JsonMapper.builder().build();

        // 객체를 JSON 문자열로 바꾼다. 빈을 주입받을 수 없는 곳에서도 한 줄로 쓸 수 있다
        public static String toString(Object object) {
            return jsonMapper.writeValueAsString(object);
        }
    }
}
