package com.back.domain.member.member.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.standard.util.Ut;
import jakarta.servlet.http.Cookie;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class ApiV1MemberControllerTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private MemberService memberService;
    @Value("${custom.jwt.secretKey}")
    private String secret;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("회원가입")
    void t1() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/members")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "usernew",
                                            "password": "1234",
                                            "nickname": "무명"
                                        }
                                        """)
                )
                .andDo(print());

        Member member = memberService.findByUsername("usernew").get();

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("join"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resultCode").value("201-1"))
                .andExpect(jsonPath("$.msg").value("%s님 환영합니다. 회원가입이 완료되었습니다.".formatted(member.getName())))
                .andExpect(jsonPath("$.data.id").value(member.getId()))
                .andExpect(jsonPath("$.data.createDate").value(Matchers.startsWith(member.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.modifyDate").value(Matchers.startsWith(member.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.name").value(member.getName()));
    }

    @Test
    @DisplayName("회원가입, 이미 존재하는 아이디로 가입하면 409")
    void t2() throws Exception {
        long countBefore = memberService.count();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/members")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "user1",
                                            "password": "1234",
                                            "nickname": "새유저"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("join"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.resultCode").value("409-1"))
                .andExpect(jsonPath("$.msg").value("이미 존재하는 아이디입니다."));

        // 실패한 가입은 회원 수를 바꾸지 않아야 한다
        assertThat(memberService.count()).isEqualTo(countBefore);
    }

    @Test
    @DisplayName("로그인")
    void t3() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "user1",
                                            "password": "1234"
                                        }
                                        """)
                )
                .andDo(print());

        Member member = memberService.findByUsername("user1").get();

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("login"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%s님 환영합니다.".formatted(member.getName())))
                .andExpect(jsonPath("$.data.item.id").value(member.getId()))
                .andExpect(jsonPath("$.data.item.createDate").value(Matchers.startsWith(member.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.item.modifyDate").value(Matchers.startsWith(member.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.item.name").value(member.getName()))
                .andExpect(jsonPath("$.data.apiKey").value(member.getApiKey()))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(result -> {
                    // 응답 body 뿐 아니라 Set-Cookie 헤더로도 apiKey 를 내려준다
                    Cookie apiKeyCookie = result.getResponse().getCookie("apiKey");
                    assertThat(apiKeyCookie).isNotNull();
                    assertThat(apiKeyCookie.getValue()).isEqualTo(member.getApiKey());
                    // 모든 경로의 요청에 함께 가고, JavaScript 에서는 읽을 수 없어야 한다
                    assertThat(apiKeyCookie.getPath()).isEqualTo("/");
                    assertThat(apiKeyCookie.isHttpOnly()).isTrue();
                    // HTTPS 로만 보내고, 다른 사이트에서 시작된 요청에는 싣지 않으며, 브라우저를 닫아도 1년 동안 남는다
                    assertThat(apiKeyCookie.getSecure()).isTrue();
                    assertThat(apiKeyCookie.getAttribute("SameSite")).isEqualTo("Strict");
                    assertThat(apiKeyCookie.getMaxAge()).isEqualTo(60 * 60 * 24 * 365);

                    // accessToken 도 같은 조건의 쿠키로 내려준다
                    Cookie accessTokenCookie = result.getResponse().getCookie("accessToken");
                    assertThat(accessTokenCookie).isNotNull();
                    assertThat(accessTokenCookie.getValue()).isNotBlank();
                    assertThat(accessTokenCookie.getPath()).isEqualTo("/");
                    assertThat(accessTokenCookie.isHttpOnly()).isTrue();
                    assertThat(accessTokenCookie.getSecure()).isTrue();
                    assertThat(accessTokenCookie.getAttribute("SameSite")).isEqualTo("Strict");
                    assertThat(accessTokenCookie.getMaxAge()).isEqualTo(60 * 60 * 24 * 365);

                    // 실제로 나가는 Set-Cookie 헤더에도 Secure 가 붙어야 한다
                    // SameSite 는 쿠키 객체로만 확인한다. MockMvc 의 가짜 응답은 setAttribute 로 넣은 속성을 헤더 문자열에 쓰지 않는다
                    // (실제 Tomcat 은 "...; Secure; HttpOnly; SameSite=Strict" 로 내보낸다)
                    assertThat(result.getResponse().getHeaders("Set-Cookie"))
                            .allSatisfy(setCookie -> assertThat(setCookie).contains("Secure"));
                });
    }

    @Test
    @DisplayName("로그인, 존재하지 않는 아이디면 401-1")
    void t4() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "nouser",
                                            "password": "1234"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("login"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("존재하지 않는 아이디입니다."));
    }

    @Test
    @DisplayName("로그인, 비밀번호가 틀리면 401-2")
    void t5() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "user1",
                                            "password": "wrong-password"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("login"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-2"))
                .andExpect(jsonPath("$.msg").value("비밀번호가 일치하지 않습니다."));
    }

    @Test
    @DisplayName("내 정보")
    @WithUserDetails("user1")
    void t6() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(actor.getId()))
                .andExpect(jsonPath("$.createDate").value(Matchers.startsWith(actor.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.modifyDate").value(Matchers.startsWith(actor.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.username").value(actor.getUsername()))
                .andExpect(jsonPath("$.name").value(actor.getName()));
    }

    @Test
    @DisplayName("내 정보, 인증정보가 없으면 401-1")
    void t7() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                )
                .andDo(print());

        // 로그인이 필요한 API 이므로 Spring Security 가 컨트롤러 전에 막는다
        resultActions
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요."));
    }

    @Test
    @DisplayName("내 정보, apiKey 쿠키로 인증")
    void t8() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        // Authorization 헤더 없이 쿠키만 보낸다 (브라우저가 자동으로 보내는 경우)
        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(new Cookie("apiKey", actor.getApiKey()))
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(actor.getId()))
                .andExpect(jsonPath("$.name").value(actor.getName()));
    }

    @Test
    @DisplayName("내 정보, Authorization 헤더와 apiKey 쿠키가 둘 다 있으면 헤더가 우선")
    void t9() throws Exception {
        Member headerActor = memberService.findByUsername("user1").get();
        Member cookieActor = memberService.findByUsername("user2").get();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer " + headerActor.getApiKey())
                                .cookie(new Cookie("apiKey", cookieActor.getApiKey()))
                )
                .andDo(print());

        resultActions
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(headerActor.getId()));
    }

    @Test
    @DisplayName("내 정보, 샘플 회원은 username 을 apiKey 로 써도 인증")
    void t10() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        // 개발 중에는 UUID 를 찾아 복사하지 않고 "Bearer user1" 만 입력해도 되게 한다
        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user1")
                )
                .andDo(print());

        resultActions
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(actor.getId()));
    }

    @Test
    @DisplayName("내 정보, Authorization: Bearer {apiKey} {accessToken} 이면 accessToken 으로 인증")
    void t12() throws Exception {
        Member apiKeyOwner = memberService.findByUsername("user1").get();
        Member accessTokenOwner = memberService.findByUsername("user2").get();

        // 둘의 주인을 일부러 다르게 해서 어느 쪽이 쓰였는지 구분한다
        String accessToken = memberService.genAccessToken(accessTokenOwner);

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer " + apiKeyOwner.getApiKey() + " " + accessToken)
                )
                .andDo(print());

        resultActions
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(accessTokenOwner.getId()));
    }

    @Test
    @DisplayName("내 정보, accessToken 이 유효하지 않으면 apiKey 로 인증")
    void t13() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer " + actor.getApiKey() + " wrong-access-token")
                )
                .andDo(print());

        resultActions
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(actor.getId()));
    }

    @Test
    @DisplayName("내 정보, apiKey 쿠키와 accessToken 쿠키가 있으면 accessToken 으로 인증")
    void t14() throws Exception {
        Member apiKeyOwner = memberService.findByUsername("user1").get();
        Member accessTokenOwner = memberService.findByUsername("user2").get();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(
                                        new Cookie("apiKey", apiKeyOwner.getApiKey()),
                                        new Cookie("accessToken", memberService.genAccessToken(accessTokenOwner))
                                )
                )
                .andDo(print());

        resultActions
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(accessTokenOwner.getId()));
    }

    @Test
    @DisplayName("내 정보, accessToken 으로 조회해도 DB 에 있는 최신 회원 정보가 나온다")
    void t15() throws Exception {
        Member actor = memberService.findByUsername("user1").get();
        String accessToken = memberService.genAccessToken(actor);

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer " + actor.getApiKey() + " " + accessToken)
                )
                .andDo(print());

        // 토큰에는 가입일·수정일이 없으므로, 내 정보처럼 정확해야 하는 응답은 DB 에서 읽어야 한다
        resultActions
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(actor.getId()))
                .andExpect(jsonPath("$.createDate").value(Matchers.startsWith(actor.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.modifyDate").value(Matchers.startsWith(actor.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.username").value(actor.getUsername()))
                .andExpect(jsonPath("$.name").value(actor.getName()));
    }

    @Test
    @DisplayName("accessToken 이 유효하지 않으면 apiKey 로 인증한 뒤 새 accessToken 을 쿠키와 응답 헤더로 준다")
    void t16() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer " + actor.getApiKey() + " wrong-access-token")
                )
                .andDo(print());

        resultActions
                .andExpect(status().isOk())
                .andExpect(result -> {
                    // 웹은 쿠키로, 앱은 응답 헤더로 새 토큰을 받는다
                    Cookie accessTokenCookie = result.getResponse().getCookie("accessToken");
                    assertThat(accessTokenCookie).isNotNull();
                    assertThat(accessTokenCookie.getValue()).isNotBlank();
                    assertThat(accessTokenCookie.getPath()).isEqualTo("/");
                    assertThat(accessTokenCookie.isHttpOnly()).isTrue();

                    String headerAuthorization = result.getResponse().getHeader("Authorization");
                    assertThat(headerAuthorization).isEqualTo(accessTokenCookie.getValue());

                    // 새 토큰은 이 회원의 것이어야 한다
                    assertThat(memberService.payload(headerAuthorization).get("id")).isEqualTo(actor.getId());
                });
    }

    @Test
    @DisplayName("만료된 accessToken 쿠키를 보내면 새 accessToken 쿠키를 받는다")
    void t18() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        // 서명은 맞지만 만료 시각이 이미 지난 토큰
        String expiredAccessToken = Ut.jwt.toString(
                secret,
                -1,
                Map.of("id", actor.getId(), "username", actor.getUsername(), "name", actor.getName())
        );

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(
                                        new Cookie("apiKey", actor.getApiKey()),
                                        new Cookie("accessToken", expiredAccessToken)
                                )
                )
                .andDo(print());

        resultActions
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(actor.getId()))
                .andExpect(result -> {
                    String newAccessToken = result.getResponse().getCookie("accessToken").getValue();

                    assertThat(newAccessToken).isNotEqualTo(expiredAccessToken);
                    assertThat(memberService.payload(newAccessToken)).isNotNull();
                });
    }

    @Test
    @DisplayName("accessToken 없이 apiKey 만 보내면 새 accessToken 을 주지 않는다")
    void t17() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer user1")
                )
                .andDo(print());

        // 토큰을 쓰지 않는 클라이언트에게는 굳이 발급하지 않는다
        resultActions
                .andExpect(status().isOk())
                .andExpect(cookie().doesNotExist("accessToken"))
                .andExpect(header().doesNotExist("Authorization"));
    }

    @Test
    @DisplayName("회원가입하면 비밀번호를 암호화해서 저장한다")
    void t19() throws Exception {
        mvc
                .perform(
                        post("/api/v1/members")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "usernew",
                                            "password": "1234",
                                            "nickname": "무명"
                                        }
                                        """)
                )
                .andDo(print())
                .andExpect(status().isCreated());

        Member member = memberService.findByUsername("usernew").get();

        // DB 가 털려도 원래 비밀번호를 알 수 없어야 한다
        assertThat(member.getPassword()).isNotEqualTo("1234");
        // 저장된 값은 되돌릴 수 없지만, 입력한 비밀번호가 맞는지는 확인할 수 있다
        assertThat(passwordEncoder.matches("1234", member.getPassword())).isTrue();
    }

    @Test
    @DisplayName("로그아웃")
    void t11() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/members/logout")
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("로그아웃 되었습니다."))
                .andExpect(result -> {
                    // HttpOnly 쿠키는 JavaScript 로 지울 수 없으므로 서버가 같은 이름·경로의 쿠키를 Max-Age=0 으로 덮어써서 지운다
                    Cookie apiKeyCookie = result.getResponse().getCookie("apiKey");
                    assertThat(apiKeyCookie).isNotNull();
                    assertThat(apiKeyCookie.getValue()).isEmpty();
                    assertThat(apiKeyCookie.getMaxAge()).isEqualTo(0);
                    assertThat(apiKeyCookie.getPath()).isEqualTo("/");
                    assertThat(apiKeyCookie.isHttpOnly()).isTrue();

                    Cookie accessTokenCookie = result.getResponse().getCookie("accessToken");
                    assertThat(accessTokenCookie).isNotNull();
                    assertThat(accessTokenCookie.getValue()).isEmpty();
                    assertThat(accessTokenCookie.getMaxAge()).isEqualTo(0);
                    assertThat(accessTokenCookie.getPath()).isEqualTo("/");
                    assertThat(accessTokenCookie.isHttpOnly()).isTrue();

                    // 지울 때도 같은 속성으로 덮어쓴다
                    assertThat(apiKeyCookie.getSecure()).isTrue();
                    assertThat(accessTokenCookie.getSecure()).isTrue();
                });
    }

    @Test
    @DisplayName("POST /logout 은 Spring Security 의 기본 로그아웃이 가로채지 않는다")
    void t20() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/logout")
                )
                .andDo(print());

        // 우리 로그아웃은 DELETE /api/v1/members/logout 이다. /logout 은 없는 주소여야 한다
        // Security 의 기본 로그아웃이 켜져 있으면 /login?logout 으로 redirect(302) 한다
        resultActions
                .andExpect(status().isNotFound());
    }
}
