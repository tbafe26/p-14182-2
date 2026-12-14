package com.back.domain.member.member.entity;

import com.back.global.exception.ServiceException;
import com.back.global.jpa.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor
public class Member extends BaseEntity {
    @Column(unique = true)
    private String username;
    private String password;
    private String nickname;
    @Column(unique = true)
    private String apiKey;

    public Member(String username, String password, String nickname) {
        this.username = username;
        this.password = password;
        this.nickname = nickname;
        this.apiKey = UUID.randomUUID().toString();
    }

    // DB 를 거치지 않고 Access Token 의 payload 만으로 회원 객체를 만든다 (영속 상태가 아님)
    public Member(int id, String username, String nickname) {
        setId(id);
        this.username = username;
        this.nickname = nickname;
    }

    public String getName() {
        return nickname;
    }

    public void modifyApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    // 지금은 역할 컬럼이 없으므로 아이디로 관리자를 정한다 (토큰으로 만든 회원 객체에도 username 은 있다)
    public boolean isAdmin() {
        return "system".equals(username) || "admin".equals(username);
    }

    // 관리자 API 에서 actor.checkAdmin() 으로 부른다
    public void checkAdmin() {
        if (!isAdmin())
            throw new ServiceException("403-3", "관리자만 이용할 수 있습니다.");
    }
}