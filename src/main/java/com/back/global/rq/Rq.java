package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Optional;

// 싱글톤 빈.
// 주입받는 HttpServletRequest·HttpServletResponse 가 proxy 라서, 메서드를 부를 때마다 현재 요청의 객체로 위임된다.
// 요청별 값을 필드에 저장하지 않으므로 Rq 자체는 요청마다 만들 필요가 없다.
@Component
@RequiredArgsConstructor
public class Rq {
    private final MemberService memberService;
    private final HttpServletRequest req;
    private final HttpServletResponse resp;

    // Authorization: Bearer {apiKey} 헤더, 없으면 apiKey 쿠키로 현재 요청을 보낸 회원을 찾는다
    public Member getActor() {
        String headerAuthorization = getHeader("Authorization", "");

        String apiKey;

        if (!headerAuthorization.isBlank()) {
            // 헤더가 있으면 헤더가 우선 (앱)
            if (!headerAuthorization.startsWith("Bearer "))
                throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

            apiKey = headerAuthorization.substring("Bearer ".length()).trim();
        } else {
            // 헤더가 없으면 브라우저가 자동으로 보낸 쿠키를 본다 (웹)
            apiKey = getCookieValue("apiKey", "");
        }

        if (apiKey.isBlank())
            throw new ServiceException("401-1", "로그인 후 이용해주세요.");

        return memberService.findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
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

    // 응답에 Set-Cookie 헤더를 붙인다
    public void setCookie(String name, String value) {
        Cookie cookie = new Cookie(name, value);
        // 모든 경로의 요청에 쿠키가 함께 가도록 한다
        cookie.setPath("/");
        // JavaScript(document.cookie)로 읽을 수 없게 한다
        cookie.setHttpOnly(true);

        resp.addCookie(cookie);
    }

    // 같은 이름·경로의 쿠키를 Max-Age=0 으로 덮어쓰면 브라우저가 그 쿠키를 지운다
    public void deleteCookie(String name) {
        Cookie cookie = new Cookie(name, "");
        cookie.setPath("/");
        cookie.setHttpOnly(true);
        cookie.setMaxAge(0);

        resp.addCookie(cookie);
    }
}
