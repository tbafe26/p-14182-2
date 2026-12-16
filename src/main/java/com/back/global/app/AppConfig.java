package com.back.global.app;

import com.back.standard.util.Ut;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.json.JsonMapper;

// 빈이 아닌 곳에서도 AppConfig.isProd() 처럼 현재 profile 을 물어볼 수 있게 static 으로 열어 둔다
@Configuration
public class AppConfig {
    private static Environment environment;

    @Autowired
    public void setEnvironment(Environment environment) {
        AppConfig.environment = environment;
    }

    // Ut.json 이 application.yaml 의 spring.jackson 설정이 적용된 매퍼 하나를 쓰게 한다
    // Ut 가 AppConfig 를 찾아오는 게 아니라, AppConfig 가 Ut 에 넣어 준다. 그래서 Ut 는 Spring 없이도 쓸 수 있다
    @Autowired
    public void setJsonMapper(JsonMapper jsonMapper) {
        Ut.json.jsonMapper = jsonMapper;
    }

    public static boolean isDev() {
        return environment.matchesProfiles("dev");
    }

    public static boolean isTest() {
        return environment.matchesProfiles("test");
    }

    public static boolean isProd() {
        return environment.matchesProfiles("prod");
    }

    public static boolean isNotProd() {
        return !isProd();
    }

    // 비밀번호를 단방향으로 바꾸고(encode), 입력값이 맞는지 확인(matches)하는 도구
    // SecurityConfig 에 두면 SecurityConfig → 인증 필터 → Rq → MemberService → SecurityConfig 로 순환 참조가 생긴다
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
