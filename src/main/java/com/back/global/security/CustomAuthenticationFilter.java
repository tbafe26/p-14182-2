package com.back.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

// 컨트롤러보다 먼저, 모든 요청을 한 번씩 거치는 인증 필터
// OncePerRequestFilter: 한 요청 안에서 forward 등으로 다시 불려도 한 번만 실행된다
@Component
@RequiredArgsConstructor
public class CustomAuthenticationFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        logger.debug("Processing request for " + request.getRequestURI());

        // 다음 필터(결국 컨트롤러)로 요청을 넘긴다. 부르지 않으면 요청이 여기서 끝난다
        filterChain.doFilter(request, response);
    }
}
