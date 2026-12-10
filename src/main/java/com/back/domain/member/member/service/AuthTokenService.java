package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import org.springframework.stereotype.Service;

import java.util.Map;

// Access Token(JWT) 을 만들고 읽는 일을 맡는다
@Service
public class AuthTokenService {
    // 1년
    private final int expireSeconds = 60 * 60 * 24 * 365;
    private final String secret = "abcdefghijklmnopqrstuvwxyz1234567890abcdefghijklmnopqrstuvwxyz1234567890";

    // 토큰만 보고 누구인지 알 수 있도록 회원 id 와 username 을 payload 에 담는다
    public String genAccessToken(Member member) {
        int id = member.getId();
        String username = member.getUsername();

        return Ut.jwt.toString(
                secret,
                expireSeconds,
                Map.of("id", id, "username", username)
        );
    }

    // 유효한 토큰이면 {id, username} 만 꺼내 돌려주고, 아니면 null
    public Map<String, Object> payload(String accessToken) {
        Map<String, Object> parsedPayload = Ut.jwt.payload(secret, accessToken);

        if (parsedPayload == null) return null;

        // JSON 숫자는 크기에 따라 Integer 나 Long 으로 읽히므로 Number 로 받아 int 로 바꾼다
        int id = ((Number) parsedPayload.get("id")).intValue();
        String username = (String) parsedPayload.get("username");

        return Map.of("id", id, "username", username);
    }
}
