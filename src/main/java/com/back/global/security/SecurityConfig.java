package com.back.global.security;

import com.back.global.rsData.RsData;
import com.back.standard.util.Ut;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.util.List;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {
    private final CustomAuthenticationFilter customAuthenticationFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) {
        http
                .authorizeHttpRequests(
                        // 위에서부터 차례로 보고 처음 맞는 규칙 하나만 적용한다. 그래서 좁은 규칙을 위에 둔다
                        auth -> auth
                                // 글·댓글 조회는 로그인 없이 볼 수 있다. {id:\d+} 는 숫자 한 칸만 맞는다
                                .requestMatchers(
                                        HttpMethod.GET,
                                        "/api/*/posts",
                                        "/api/*/posts/{id:\\d+}",
                                        "/api/*/posts/{postId:\\d+}/comments",
                                        "/api/*/posts/{postId:\\d+}/comments/{id:\\d+}"
                                ).permitAll()
                                // 로그인·로그아웃·회원가입은 아직 로그인하지 않은 사람이 부른다
                                .requestMatchers(
                                        "/api/*/members/login",
                                        "/api/*/members/logout"
                                ).permitAll()
                                .requestMatchers(
                                        HttpMethod.POST,
                                        "/api/*/members"
                                ).permitAll()
                                // * 는 경로 한 칸(v1, v2 …), ** 는 그 뒤의 모든 경로
                                // 필터가 관리자에게 붙인 ROLE_ADMIN 권한이 있어야 들어갈 수 있다
                                .requestMatchers("/api/*/adm/**").hasRole("ADMIN")
                                // 위에서 열어 두지 않은 API 는 모두 로그인해야 쓸 수 있다
                                .requestMatchers("/api/*/**").authenticated()
                                // API 가 아닌 요청(H2 콘솔, Swagger, 홈 화면 등)은 막지 않는다
                                .anyRequest().permitAll()
                )
                .headers(
                        headers -> headers
                                // H2 콘솔은 frame 안에서 화면을 그리므로 같은 출처의 frame 은 허용한다
                                .frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin)
                )
                // 브라우저 form 이 아니라 JSON API 이고, 인증에 header 도 쓰므로 CSRF 토큰 검사는 끈다
                .csrf(AbstractHttpConfigurer::disable)
                // REST API 에서 쓰지 않는 Security 기능은 끈다. 켜 두면 우리 모르게 요청을 가로챈다
                // 폼 로그인 화면, HTTP Basic 인증, POST /logout 을 처리하는 기본 로그아웃
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // 인증은 요청마다 apiKey·accessToken 으로 하므로 서버 세션을 만들지 않는다
                .sessionManagement(
                        sessionManagement -> sessionManagement
                                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                // CORS 는 Security 필터에서 처리한다. preflight(OPTIONS)는 쿠키도 Authorization 도 없이 오므로
                // 인증 검사보다 먼저 답해야 한다. 허용한 출처면 200 과 허용 헤더, 아니면 403
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // 폼 로그인을 처리하는 기본 필터보다 앞에 우리 인증 필터를 끼운다
                .addFilterBefore(customAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                // Security 가 막을 때의 기본 응답(빈 본문)을 우리 API 의 RsData 모양으로 바꾼다
                .exceptionHandling(
                        exceptionHandling -> exceptionHandling
                                // 누구인지 모르는 요청(익명)이 막혔을 때
                                .authenticationEntryPoint(
                                        (request, response, authException) ->
                                                writeRsData(response, new RsData<>("401-1", "로그인 후 이용해주세요."))
                                )
                                // 누구인지는 알지만 권한이 없어 막혔을 때
                                .accessDeniedHandler(
                                        (request, response, accessDeniedException) ->
                                                writeRsData(response, new RsData<>("403-3", "관리자만 이용할 수 있습니다."))
                                )
                );

        return http.build();
    }

    @Bean
    public UrlBasedCorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // 이 출처의 화면에서 보낸 요청만 응답을 읽을 수 있다
        configuration.setAllowedOrigins(List.of("https://cdpn.io", "http://localhost:3000"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        // 다른 출처에서도 쿠키를 싣고 받을 수 있게 한다. 이때는 출처를 "*" 로 열 수 없다
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);

        return source;
    }

    // 컨트롤러 밖이라 GlobalExceptionHandler 가 잡지 못하므로, 같은 모양의 JSON 을 직접 쓴다
    private void writeRsData(HttpServletResponse response, RsData<Void> rsData) throws IOException {
        response.setStatus(rsData.statusCode());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        // charset 을 정하지 않으면 한글 msg 가 깨진다
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(Ut.json.toString(rsData));
    }
}
