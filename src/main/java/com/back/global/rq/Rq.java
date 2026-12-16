package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import com.back.global.security.SecurityUser;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

// 싱글톤 빈.
// 주입받는 HttpServletRequest·HttpServletResponse 가 proxy 라서, 메서드를 부를 때마다 현재 요청의 객체로 위임된다.
// 요청한 회원은 필드에 두지 않고 요청마다 따로 있는 SecurityContext 에서 꺼내므로, Rq 자체는 요청마다 만들 필요가 없다.
@Component
@RequiredArgsConstructor
public class Rq {
    private final MemberService memberService;
    private final HttpServletRequest req;
    private final HttpServletResponse resp;

    // 현재 요청을 보낸 회원. 인증 필터가 SecurityContext 에 넣어 둔 SecurityUser 로 만든다 (DB 조회 없음)
    // 로그인이 필요한 API 는 Security 가 미리 막으므로 그런 API 의 컨트롤러에서는 항상 있고, 익명 요청이면 null
    public Member getActor() {
        return Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .map(Authentication::getPrincipal)
                .filter(principal -> principal instanceof SecurityUser)
                .map(principal -> (SecurityUser) principal)
                .map(securityUser -> new Member(securityUser.getId(), securityUser.getUsername(), securityUser.getName()))
                .orElse(null);
    }

    // 요청에 실린 인증 정보. 없으면 빈 문자열
    public record AuthTokens(String apiKey, String accessToken) {
        public boolean isEmpty() {
            return apiKey.isBlank() && accessToken.isBlank();
        }
    }

    // Authorization: Bearer {apiKey} {accessToken} 헤더, 없으면 apiKey·accessToken 쿠키에서 꺼낸다
    public AuthTokens getAuthTokens() {
        String headerAuthorization = getHeader("Authorization", "");

        if (!headerAuthorization.isBlank()) {
            // 헤더가 있으면 헤더가 우선 (앱)
            if (!headerAuthorization.startsWith("Bearer "))
                throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

            String[] tokens = headerAuthorization.substring("Bearer ".length()).trim().split(" ", 2);

            return new AuthTokens(
                    tokens[0],
                    tokens.length == 2 ? tokens[1].trim() : ""
            );
        }

        // 헤더가 없으면 브라우저가 자동으로 보낸 쿠키를 본다 (웹)
        return new AuthTokens(
                getCookieValue("apiKey", ""),
                getCookieValue("accessToken", "")
        );
    }

    public Optional<Member> findByAccessToken(String accessToken) {
        if (accessToken.isBlank()) return Optional.empty();

        Map<String, Object> payload = memberService.payload(accessToken);

        if (payload == null) return Optional.empty();

        int id = (int) payload.get("id");
        String username = (String) payload.get("username");
        String name = (String) payload.get("name");

        // 서명이 맞으면 payload 를 믿고 DB 조회 없이 회원 객체를 만든다
        return Optional.of(new Member(id, username, name));
    }

    public Member findByApiKey(String apiKey) {
        return memberService.findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
    }

    // 토큰을 보냈는데 쓸 수 없었을 때 새로 발급한다 (웹은 쿠키, 앱은 응답 헤더로 받는다)
    public void refreshAccessToken(Member member) {
        String newAccessToken = memberService.genAccessToken(member);

        setCookie("accessToken", newAccessToken);
        setHeader("Authorization", newAccessToken);
    }

    // 이름이 name 인 헤더 값, 없거나 비어 있으면 defaultValue
    private String getHeader(String name, String defaultValue) {
        return Optional
                .ofNullable(req.getHeader(name))
                .filter(headerValue -> !headerValue.isBlank())
                .orElse(defaultValue);
    }

    // 이름이 name 인 쿠키 값, 없거나 비어 있으면 defaultValue
    private String getCookieValue(String name, String defaultValue) {
        // 쿠키가 하나도 없으면 getCookies() 는 빈 배열이 아니라 null 을 준다
        return Arrays.stream(Optional.ofNullable(req.getCookies()).orElse(new Cookie[0]))
                .filter(cookie -> name.equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> value != null && !value.isBlank())
                .findFirst()
                .orElse(defaultValue);
    }

    // 응답 헤더를 정한다
    public void setHeader(String name, String value) {
        resp.setHeader(name, value);
    }

    // 응답에 Set-Cookie 헤더를 붙인다
    // 값이 null 이거나 비어 있으면 그 쿠키를 지우라는 뜻으로 본다
    public void setCookie(String name, String value) {
        if (value == null) value = "";

        Cookie cookie = new Cookie(name, value);
        // 모든 경로의 요청에 쿠키가 함께 가도록 한다
        cookie.setPath("/");
        // JavaScript(document.cookie)로 읽을 수 없게 한다
        cookie.setHttpOnly(true);
        // HTTPS 요청에만 싣는다. 브라우저는 localhost 를 안전한 출처로 보므로 개발 중 http://localhost 에서도 쓸 수 있다
        cookie.setSecure(true);
        // 다른 사이트에서 시작된 요청(링크, form, fetch)에는 싣지 않는다. CSRF 토큰 검사를 껐으므로 여기서 막는다
        cookie.setAttribute("SameSite", "Strict");
        // Domain 은 정하지 않는다. 그러면 쿠키를 준 호스트에만 실려 범위가 가장 좁다

        // 같은 이름·경로의 쿠키를 Max-Age=0 으로 덮어쓰면 브라우저가 그 쿠키를 지운다
        // 값이 있으면 1년 동안 남긴다 (Max-Age 가 없으면 브라우저를 닫을 때 사라진다)
        if (value.isBlank()) cookie.setMaxAge(0);
        else cookie.setMaxAge(60 * 60 * 24 * 365);

        resp.addCookie(cookie);
    }

    public void deleteCookie(String name) {
        setCookie(name, null);
    }
}
