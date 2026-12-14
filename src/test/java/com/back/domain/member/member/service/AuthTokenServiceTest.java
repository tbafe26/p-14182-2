package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ActiveProfiles("test")
@SpringBootTest
@Transactional
public class AuthTokenServiceTest {
    @Autowired
    private MemberService memberService;
    @Autowired
    private AuthTokenService authTokenService;

    @Value("${custom.accessToken.expirationSeconds}")
    private int expireSeconds;

    @Value("${custom.jwt.secretKey}")
    private String secret;

    @Test
    @DisplayName("AuthTokenService 빈이 존재한다")
    void t1() {
        assertThat(authTokenService).isNotNull();
    }

    @Test
    @DisplayName("jjwt 로 JWT 만들기, {name=\"Paul\", age=23}, 그리고 서명 확인 후 payload 꺼내기")
    void t2() {
        SecretKey secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));

        Date issuedAt = new Date();
        Date expiration = new Date(issuedAt.getTime() + 1000L * expireSeconds);

        Map<String, Object> payload = Map.of("name", "Paul", "age", 23);

        String jwt = Jwts.builder()
                .claims(payload) // payload 에 담을 내용
                .issuedAt(issuedAt) // iat: 발급 시각
                .expiration(expiration) // exp: 만료 시각
                .signWith(secretKey) // secret 으로 서명 (키 길이에 맞춰 HS512 가 골라진다)
                .compact();

        // header.payload.signature 세 부분이 점으로 이어진 문자열
        assertThat(jwt).isNotBlank();
        assertThat(jwt.split("\\.")).hasSize(3);

        // 같은 secret 으로 서명을 확인하면 payload 를 꺼낼 수 있다 (iat, exp 도 함께 들어 있다)
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(jwt)
                .getPayload();

        assertThat(new LinkedHashMap<>(claims)).containsAllEntriesOf(payload);

        // 다른 secret 으로 확인하면 서명이 맞지 않아 예외가 난다
        SecretKey otherKey = Keys.hmacShaKeyFor(secret.toUpperCase().getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> Jwts.parser()
                .verifyWith(otherKey)
                .build()
                .parseSignedClaims(jwt)
        ).isInstanceOf(SignatureException.class);
    }

    @Test
    @DisplayName("Ut.jwt.toString 으로 JWT 만들기, {name=\"Paul\", age=23}, 그리고 Ut.jwt.isValid 로 유효성 확인, Ut.jwt.payload 로 payload 꺼내기")
    void t3() {
        Map<String, Object> payload = Map.of("name", "Paul", "age", 23);

        String jwt = Ut.jwt.toString(
                secret,
                expireSeconds,
                payload
        );

        assertThat(jwt).isNotBlank();
        assertThat(jwt.split("\\.")).hasSize(3);

        assertThat(Ut.jwt.isValid(secret, jwt)).isTrue();
        // 다른 secret, 형식이 깨진 문자열, 만료된 토큰은 유효하지 않다
        assertThat(Ut.jwt.isValid(secret.toUpperCase(), jwt)).isFalse();
        assertThat(Ut.jwt.isValid(secret, "abc.def.ghi")).isFalse();
        assertThat(Ut.jwt.isValid(secret, Ut.jwt.toString(secret, -1, Map.of("name", "Paul")))).isFalse();

        assertThat(Ut.jwt.payload(secret, jwt)).containsAllEntriesOf(payload);
        assertThat(Ut.jwt.payload(secret.toUpperCase(), jwt)).isNull();
    }

    @Test
    @DisplayName("authTokenService.genAccessToken(member), authTokenService.payload(accessToken)")
    void t4() {
        Member memberUser1 = memberService.findByUsername("user1").get();

        String accessToken = authTokenService.genAccessToken(memberUser1);

        assertThat(accessToken).isNotBlank();

        System.out.println("accessToken = " + accessToken);

        Map<String, Object> parsedPayload = authTokenService.payload(accessToken);

        assertThat(parsedPayload).isEqualTo(
                Map.of(
                        "id", memberUser1.getId(),
                        "username", memberUser1.getUsername(),
                        "name", memberUser1.getName()
                )
        );

        assertThat(authTokenService.payload("abc.def.ghi")).isNull();
    }
}
