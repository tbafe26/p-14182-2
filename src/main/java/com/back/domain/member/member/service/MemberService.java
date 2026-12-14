package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.repository.MemberRepository;
import com.back.global.exception.ServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MemberService {
    private final AuthTokenService authTokenService;
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;

    public long count() {
        return memberRepository.count();
    }

    public Member join(String username, String password, String nickname) {
        // 같은 아이디가 이미 있으면 가입을 막는다 (어느 경로로 가입하든 같은 규칙이 적용된다)
        findByUsername(username)
                .ifPresent(_ -> {
                    throw new ServiceException("409-1", "이미 존재하는 아이디입니다.");
                });

        // 원래 비밀번호 대신 되돌릴 수 없게 바꾼 값을 저장한다
        Member member = new Member(username, passwordEncoder.encode(password), nickname);

        return memberRepository.save(member);
    }

    // 저장된 값은 되돌릴 수 없으므로 equals 가 아니라 matches 로 비교한다
    public void checkPassword(Member member, String rawPassword) {
        if (!passwordEncoder.matches(rawPassword, member.getPassword()))
            throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");
    }

    public Optional<Member> findByUsername(String username) {
        return memberRepository.findByUsername(username);
    }

    public Optional<Member> findByApiKey(String apiKey) {
        return memberRepository.findByApiKey(apiKey);
    }

    public List<Member> findAll() {
        return memberRepository.findAll();
    }

    public Optional<Member> findById(int id) {
        return memberRepository.findById(id);
    }

    public String genAccessToken(Member member) {
        return authTokenService.genAccessToken(member);
    }

    // 유효한 accessToken 이면 {id, username}, 아니면 null
    public Map<String, Object> payload(String accessToken) {
        return authTokenService.payload(accessToken);
    }
}