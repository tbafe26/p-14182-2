package com.back.global.security;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

// Security 가 기본으로 쓰는 User 에는 username·password·권한만 있다
// 우리 회원의 id 와 이름도 함께 들고 다니도록 넓힌 클래스
@Getter
public class SecurityUser extends User {
    private final int id;
    private final String name;

    public SecurityUser(
            int id,
            String username,
            String name,
            Collection<? extends GrantedAuthority> authorities
    ) {
        // REST API 에서는 Security 가 비밀번호로 인증하지 않으므로 비밀번호는 비워 둔다
        super(username, "", authorities);
        this.id = id;
        this.name = name;
    }
}
