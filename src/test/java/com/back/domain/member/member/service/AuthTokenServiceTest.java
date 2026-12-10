package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@SpringBootTest
@Transactional
public class AuthTokenServiceTest {
    @Autowired
    private MemberService memberService;
    @Autowired
    private AuthTokenService authTokenService;

    // 1년
    private final int expireSeconds = 60 * 60 * 24 * 365;
    // HS512 로 서명하려면 64바이트 이상이어야 한다
    private final String secret = "abcdefghijklmnopqrstuvwxyz1234567890abcdefghijklmnopqrstuvwxyz1234567890";

    @Test
    @DisplayName("AuthTokenService 빈이 존재한다")
    void t1() {
        assertThat(authTokenService).isNotNull();
    }

    @Test
    @DisplayName("jjwt 로 JWT 만들기, {name=\"Paul\", age=23}")
    void t2() {
        SecretKey secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

        Date issuedAt = new Date();
        Date expiration = new Date(issuedAt.getTime() + 1000L * expireSeconds);

        String jwt = Jwts.builder()
                .claims(Map.of("name", "Paul", "age", 23)) // payload 에 담을 내용
                .issuedAt(issuedAt) // iat: 발급 시각
                .expiration(expiration) // exp: 만료 시각
                .signWith(secretKey) // secret 으로 서명 (키 길이에 맞춰 HS512 가 골라진다)
                .compact();

        // header.payload.signature 세 부분이 점으로 이어진 문자열
        assertThat(jwt).isNotBlank();
        assertThat(jwt.split("\\.")).hasSize(3);

        System.out.println("jwt = " + jwt);
    }

    @Test
    @DisplayName("Ut.jwt.toString 으로 JWT 만들기, {name=\"Paul\", age=23}")
    void t3() {
        String jwt = Ut.jwt.toString(
                secret,
                expireSeconds,
                Map.of("name", "Paul", "age", 23)
        );

        assertThat(jwt).isNotBlank();
        assertThat(jwt.split("\\.")).hasSize(3);
    }

    @Test
    @DisplayName("authTokenService.genAccessToken(member)")
    void t4() {
        Member memberUser1 = memberService.findByUsername("user1").get();

        String accessToken = authTokenService.genAccessToken(memberUser1);

        assertThat(accessToken).isNotBlank();

        System.out.println("accessToken = " + accessToken);
    }
}
