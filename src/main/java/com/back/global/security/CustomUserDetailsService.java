package com.back.global.security;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

// username 으로 우리 회원을 찾아 Security 가 아는 사용자(SecurityUser)로 돌려준다
// 폼 로그인을 쓰는 프로젝트라면 Security 가 이 사용자의 비밀번호와 입력값을 비교해 인증한다
// 우리는 인증을 필터에서 직접 하므로, 지금은 테스트의 @WithUserDetails 가 인증된 사용자를 만들 때 쓴다
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {
    private final MemberService memberService;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Member member = memberService.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("사용자를 찾을 수 없습니다."));

        return new SecurityUser(
                member.getId(),
                member.getUsername(),
                member.getName(),
                member.getAuthorities()
        );
    }
}
