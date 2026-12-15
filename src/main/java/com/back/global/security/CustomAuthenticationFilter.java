package com.back.global.security;

import com.back.domain.member.member.entity.Member;
import com.back.global.exception.ServiceException;
import com.back.global.rq.Rq;
import com.back.global.rsData.RsData;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Collection;
import java.util.List;

// 컨트롤러보다 먼저, 모든 요청을 한 번씩 거치는 인증 필터
// OncePerRequestFilter: 한 요청 안에서 forward 등으로 다시 불려도 한 번만 실행된다
@Component
@RequiredArgsConstructor
public class CustomAuthenticationFilter extends OncePerRequestFilter {
    private final Rq rq;
    private final JsonMapper jsonMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        logger.debug("Processing request for " + request.getRequestURI());

        try {
            work(request, response, filterChain);
        } catch (ServiceException e) {
            // 필터는 컨트롤러 밖이라 GlobalExceptionHandler 가 잡지 못한다. 같은 모양의 응답을 여기서 직접 쓴다
            RsData<Void> rsData = e.getRsData();

            response.setStatus(rsData.statusCode());
            // charset 을 정하지 않으면 한글 msg 가 깨진다
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(jsonMapper.writeValueAsString(rsData));
        }
    }

    private void work(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        // API 요청이 아니면 (H2 콘솔, Swagger 화면 등) 인증하지 않는다
        if (!request.getRequestURI().startsWith("/api/")) {
            filterChain.doFilter(request, response);
            return;
        }

        // 로그인·로그아웃·회원가입은 예전 쿠키가 남아 있어도 막히면 안 된다
        if (isAuthFree(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        Rq.AuthTokens authTokens = rq.getAuthTokens();

        // 인증 정보가 없으면 익명 요청으로 넘긴다. 로그인이 필요한 API 인지는 SecurityConfig 의 규칙이 판단한다
        if (authTokens.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        if (authTokens.apiKey().isBlank())
            throw new ServiceException("401-1", "로그인 후 이용해주세요.");

        // 인증 정보를 보냈다면 여기서 확인하고, 틀리면 컨트롤러까지 가지 않고 거절한다
        Member actor = rq.findByAccessToken(authTokens.accessToken()).orElse(null);

        if (actor == null) {
            actor = rq.findByApiKey(authTokens.apiKey());

            // 토큰을 보냈는데 쓸 수 없었다면, 어느 API 를 부르든 여기서 한 번만 새로 발급한다
            if (!authTokens.accessToken().isBlank()) rq.refreshAccessToken(actor);
        }

        // 컨트롤러가 rq.getActor() 로 다시 인증하지 않고 이 회원을 쓰도록 요청 범위 Rq 에 넣어 둔다
        rq.setActor(actor);

        // Spring Security 는 우리 Member 를 모른다. 인증된 회원을 Security 가 아는 모양(UserDetails)으로 바꿔 알려 준다
        // 이 객체는 Security 가 인증하려고 쓰는 게 아니다. 인증은 위에서 우리 방식으로 이미 끝났다
        // 관리자인지는 우리가 판단하고, Security 에는 ROLE_ADMIN 권한으로 알려 준다
        // hasRole("ADMIN") 은 "ROLE_" 를 붙인 ROLE_ADMIN 권한이 있는지 본다
        Collection<? extends GrantedAuthority> authorities = actor.isAdmin()
                ? List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                : List.of();

        UserDetails user = new SecurityUser(
                actor.getId(),
                actor.getUsername(),
                actor.getName(),
                authorities
        );

        Authentication authentication = new UsernamePasswordAuthenticationToken(
                user,
                user.getPassword(),
                user.getAuthorities()
        );

        // 이 요청이 끝날 때까지 Security 는 이 요청을 인증된 사용자의 요청으로 본다
        SecurityContextHolder
                .getContext()
                .setAuthentication(authentication);

        logger.debug("actor : " + actor.getUsername() + ", authorities : " + authentication.getAuthorities());

        filterChain.doFilter(request, response);
    }

    private boolean isAuthFree(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String method = request.getMethod();

        return uri.equals("/api/v1/members/login")
                || uri.equals("/api/v1/members/logout")
                || (uri.equals("/api/v1/members") && method.equals("POST"));
    }
}
