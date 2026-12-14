package com.back.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {
    private final CustomAuthenticationFilter customAuthenticationFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) {
        http
                .authorizeHttpRequests(
                        auth -> auth
                                .requestMatchers("/favicon.ico").permitAll()
                                .requestMatchers("/h2-console/**").permitAll()
                                // 지금은 인증·인가를 우리 코드(Rq)가 하므로 Spring Security 는 모든 요청을 통과시킨다
                                .requestMatchers("/**").permitAll()
                                .anyRequest().authenticated()
                )
                .headers(
                        headers -> headers
                                // H2 콘솔은 frame 안에서 화면을 그리므로 같은 출처의 frame 은 허용한다
                                .frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin)
                )
                // 브라우저 form 이 아니라 JSON API 이고, 인증에 header 도 쓰므로 CSRF 토큰 검사는 끈다
                .csrf(AbstractHttpConfigurer::disable)
                // 폼 로그인을 처리하는 기본 필터보다 앞에 우리 인증 필터를 끼운다
                .addFilterBefore(customAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    // 비밀번호를 단방향으로 바꾸고(encode), 입력값이 맞는지 확인(matches)하는 도구
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
