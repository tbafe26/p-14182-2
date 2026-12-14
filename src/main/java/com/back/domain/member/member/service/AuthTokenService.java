package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;

// Access Token(JWT) 을 만들고 읽는 일을 맡는다
// 바깥에서는 MemberService 를 거쳐서만 쓰도록 메서드를 패키지 안에만 공개한다
@Service
public class AuthTokenService {
    // 값은 application.yaml 에서 읽는다 (운영에서는 환경 변수 등으로 덮어써서 secret 이 코드에 남지 않게 한다)
    @Value("${custom.accessToken.expirationSeconds}")
    private int expireSeconds;

    @Value("${custom.jwt.secretKey}")
    private String secret;

    // 토큰만 보고 누구인지 알 수 있도록 회원 id, username 과 화면에 자주 쓰는 이름을 payload 에 담는다
    String genAccessToken(Member member) {
        int id = member.getId();
        String username = member.getUsername();
        String name = member.getName();

        return Ut.jwt.toString(
                secret,
                expireSeconds,
                Map.of("id", id, "username", username, "name", name)
        );
    }

    // 유효한 토큰이면 {id, username, name} 만 꺼내 돌려주고, 아니면 null
    Map<String, Object> payload(String accessToken) {
        Map<String, Object> parsedPayload = Ut.jwt.payload(secret, accessToken);

        if (parsedPayload == null) return null;

        // JSON 숫자는 크기에 따라 Integer 나 Long 으로 읽히므로 Number 로 받아 int 로 바꾼다
        int id = ((Number) parsedPayload.get("id")).intValue();
        String username = (String) parsedPayload.get("username");
        String name = (String) parsedPayload.get("name");

        return Map.of("id", id, "username", username, "name", name);
    }
}
