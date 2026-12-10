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
}
