package com.back.domain.post.post.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import jakarta.servlet.http.Cookie;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class ApiV1PostControllerTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private PostService postService;
    // 실제 MemberService 를 감싸서, 요청 처리 중 어떤 메서드가 불렸는지 확인할 수 있게 한다
    @MockitoSpyBean
    private MemberService memberService;


    @Test
    @DisplayName("글 작성")
    @WithUserDetails("user1")
    void t1() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        Post post = postService.findLatest().get();

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resultCode").value("201-1"))
                .andExpect(jsonPath("$.msg").value("%d번 글이 작성되었습니다.".formatted(post.getId())))
                .andExpect(jsonPath("$.data.id").value(post.getId()))
                .andExpect(jsonPath("$.data.createDate").value(Matchers.startsWith(post.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.modifyDate").value(Matchers.startsWith(post.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.authorId").value(post.getAuthor().getId()))
                .andExpect(jsonPath("$.data.authorName").value(post.getAuthor().getName()))
                .andExpect(jsonPath("$.data.title").value("제목"))
                .andExpect(jsonPath("$.data.content").value("내용"));
    }

    @Test
    @DisplayName("글 작성, without title")
    // 로그인한 사용자의 요청이어야 본문 검증까지 간다. 로그인하지 않았다면 Security 가 먼저 401 로 막는다
    @WithUserDetails("user1")
    void t7() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.resultCode").value("400-1"))
                .andExpect(jsonPath("$.msg").value("""
                        title-NotBlank-must not be blank
                        title-Size-size must be between 2 and 100
                        """.stripIndent().trim()));
    }

    @Test
    @DisplayName("글 작성, without content")
    @WithUserDetails("user1")
    void t8() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": ""
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.resultCode").value("400-1"))
                .andExpect(jsonPath("$.msg").value("""
                        content-NotBlank-must not be blank
                        content-Size-size must be between 2 and 5000
                        """.stripIndent().trim()));
    }

    @Test
    @DisplayName("글 작성, with wrong json syntax")
    @WithUserDetails("user1")
    void t9() throws Exception {
        String wrongJsonBody = """
                {
                    "title": 제목",
                    content": "내용"
                """;

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(wrongJsonBody)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.resultCode").value("400-1"))
                .andExpect(jsonPath("$.msg").value("요청 본문이 올바르지 않습니다.".stripIndent().trim()));
    }

    @Test
    @DisplayName("글 작성, without Authorization header")
    void t10() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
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
    @DisplayName("글 작성, with wrong apiKey")
    void t11() throws Exception {
        // 길이 검증(30~50자)은 통과하지만 어떤 회원에게도 없는 apiKey
        String wrongApiKey = "00000000-0000-0000-0000-000000000000";

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + wrongApiKey)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        // 인증 필터에서 막혀 컨트롤러까지 오지 않는다
        resultActions
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-3"))
                .andExpect(jsonPath("$.msg").value("API 키가 유효하지 않습니다."));
    }

    @Test
    @DisplayName("글 작성, Authorization 헤더가 Bearer 형식이 아니면 401-2")
    void t14() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Token " + actor.getApiKey())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        // 인증 필터에서 막혀 컨트롤러까지 오지 않는다
        resultActions
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-2"))
                .andExpect(jsonPath("$.msg").value("Authorization 헤더가 Bearer 형식이 아닙니다."));
    }

    @Test
    @DisplayName("글 작성, apiKey 가 틀려도 accessToken 이 유효하면 성공")
    void t15() throws Exception {
        Member actor = memberService.findByUsername("user1").get();
        String actorAccessToken = memberService.genAccessToken(actor);

        // accessToken 이 유효하면 apiKey 는 확인하지 않는다
        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer wrong-api-key " + actorAccessToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.authorId").value(actor.getId()))
                // 토큰으로 만든 회원 객체에도 응답에 보여 줄 이름은 있어야 한다
                .andExpect(jsonPath("$.data.authorName").value(actor.getName()));
    }

    @Test
    @DisplayName("글 작성, apiKey 쿠키가 틀려도 accessToken 쿠키가 유효하면 성공")
    void t16() throws Exception {
        Member actor = memberService.findByUsername("user1").get();
        String actorAccessToken = memberService.genAccessToken(actor);

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .cookie(
                                        new Cookie("apiKey", "wrong-api-key"),
                                        new Cookie("accessToken", actorAccessToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("write"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.authorId").value(actor.getId()));
    }

    @Test
    @DisplayName("글 작성, accessToken 이 유효하면 회원을 DB 에서 찾지 않는다")
    void t17() throws Exception {
        Member actor = memberService.findByUsername("user1").get();
        String actorAccessToken = memberService.genAccessToken(actor);

        // 위 준비 과정의 호출 기록은 지우고, 요청을 처리하는 동안의 호출만 본다
        clearInvocations(memberService);

        mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + actor.getApiKey() + " " + actorAccessToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print())
                .andExpect(status().isCreated());

        // 토큰의 서명만 확인하고 payload 로 회원을 만들어야 한다
        verify(memberService, never()).findById(anyInt());
        verify(memberService, never()).findByApiKey(anyString());
    }


    @Test
    @DisplayName("글 수정")
    @WithUserDetails("user1")
    void t2() throws Exception {
        int id = 1;
        // 1번 글의 작성자는 user1

        ResultActions resultActions = mvc
                .perform(
                        put("/api/v1/posts/" + id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목 new",
                                            "content": "내용 new"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("modify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%d번 글이 수정되었습니다.".formatted(id)));
    }

    @Test
    @DisplayName("글 수정, 작성자가 아니면 403-1")
    @WithUserDetails("user2")
    void t12() throws Exception {
        int id = 1;
        // 1번 글의 작성자는 user1 이므로 user2 는 수정할 수 없다

        ResultActions resultActions = mvc
                .perform(
                        put("/api/v1/posts/" + id)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목 new",
                                            "content": "내용 new"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("modify"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.resultCode").value("403-1"))
                .andExpect(jsonPath("$.msg").value("%d번 글 수정 권한이 없습니다.".formatted(id)));
    }

    @Test
    @DisplayName("글 삭제")
    @WithUserDetails("user1")
    void t3() throws Exception {
        int id = 1;
        // 1번 글의 작성자는 user1

        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/posts/" + id)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("delete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%d번 글이 삭제되었습니다.".formatted(id)));
    }

    @Test
    @DisplayName("글 삭제, 작성자가 아니면 403-2")
    @WithUserDetails("user2")
    void t13() throws Exception {
        int id = 1;
        // 1번 글의 작성자는 user1 이므로 user2 는 삭제할 수 없다

        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/posts/" + id)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("delete"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.resultCode").value("403-2"))
                .andExpect(jsonPath("$.msg").value("%d번 글 삭제 권한이 없습니다.".formatted(id)));
    }


    @Test
    @DisplayName("글 단건조회")
    void t4() throws Exception {
        int id = 1;

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/posts/" + id)
                )
                .andDo(print());

        Post post = postService.findById(id).get();

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("getItem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(post.getId()))
                .andExpect(jsonPath("$.createDate").value(Matchers.startsWith(post.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.modifyDate").value(Matchers.startsWith(post.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.authorId").value(post.getAuthor().getId()))
                .andExpect(jsonPath("$.authorName").value(post.getAuthor().getName()))
                .andExpect(jsonPath("$.title").value(post.getTitle()))
                .andExpect(jsonPath("$.content").value(post.getContent()));
    }

    @Test
    @DisplayName("글 단건조회, 404")
    void t6() throws Exception {
        int id = Integer.MAX_VALUE;

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/posts/" + id)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("getItem"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.resultCode").value("404-1"))
                .andExpect(jsonPath("$.msg").value("해당 데이터가 존재하지 않습니다."));
    }


    @Test
    @DisplayName("글 다건조회")
    void t5() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/posts")
                )
                .andDo(print());

        List<Post> posts = postService.findAll();

        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("getItems"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(posts.size()));

        for (int i = 0; i < posts.size(); i++) {
            Post post = posts.get(i);
            resultActions
                    .andExpect(jsonPath("$[%d].id".formatted(i)).value(post.getId()))
                    .andExpect(jsonPath("$[%d].createDate".formatted(i)).value(Matchers.startsWith(post.getCreateDate().toString().substring(0, 20))))
                    .andExpect(jsonPath("$[%d].modifyDate".formatted(i)).value(Matchers.startsWith(post.getModifyDate().toString().substring(0, 20))))
                    .andExpect(jsonPath("$[%d].authorId".formatted(i)).value(post.getAuthor().getId()))
                    .andExpect(jsonPath("$[%d].authorName".formatted(i)).value(post.getAuthor().getName()))
                    .andExpect(jsonPath("$[%d].title".formatted(i)).value(post.getTitle()))
                    .andExpect(jsonPath("$[%d].content".formatted(i)).value(post.getContent()));
        }
    }

    @Test
    @DisplayName("글 다건조회처럼 로그인이 필요 없는 API 도, 쓸 수 없는 accessToken 을 보내면 새 accessToken 을 받는다")
    void t18() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/posts")
                                .cookie(
                                        new Cookie("apiKey", actor.getApiKey()),
                                        new Cookie("accessToken", "wrong-access-token")
                                )
                )
                .andDo(print());

        // 컨트롤러가 rq.getActor() 를 부르지 않아도, 인증 필터를 지나면서 토큰이 새로 발급돼야 한다
        resultActions
                .andExpect(handler().handlerType(ApiV1PostController.class))
                .andExpect(handler().methodName("getItems"))
                .andExpect(status().isOk())
                .andExpect(result -> {
                    List<String> accessTokenSetCookies = result.getResponse().getHeaders("Set-Cookie")
                            .stream()
                            .filter(setCookie -> setCookie.startsWith("accessToken="))
                            .toList();

                    // 필터와 컨트롤러가 각각 발급해 Set-Cookie 가 두 번 붙으면 안 된다
                    assertThat(accessTokenSetCookies).hasSize(1);
                    assertThat(result.getResponse().getHeader("Authorization")).isNotBlank();
                });
    }

    @Test
    @DisplayName("글 작성, 쓸 수 없는 accessToken 을 보내면 새 accessToken 을 한 번만 받는다")
    void t19() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        ResultActions resultActions = mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + actor.getApiKey() + " wrong-access-token")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print());

        resultActions
                .andExpect(status().isCreated())
                .andExpect(result -> {
                    List<String> accessTokenSetCookies = result.getResponse().getHeaders("Set-Cookie")
                            .stream()
                            .filter(setCookie -> setCookie.startsWith("accessToken="))
                            .toList();

                    assertThat(accessTokenSetCookies).hasSize(1);
                });
    }

    @Test
    @DisplayName("글 작성, apiKey 로만 인증하면 회원을 DB 에서 한 번만 찾는다")
    void t20() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        clearInvocations(memberService);

        mvc
                .perform(
                        post("/api/v1/posts")
                                .header("Authorization", "Bearer " + actor.getApiKey())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print())
                .andExpect(status().isCreated());

        // 인증은 필터에서 한 번만 한다. 컨트롤러가 회원을 물을 때 다시 찾으면 안 된다
        verify(memberService, times(1)).findByApiKey(actor.getApiKey());
    }

    @Test
    @DisplayName("글 작성, 로그인하지 않아 막혀도 서버에 세션을 만들지 않는다")
    void t21() throws Exception {
        mvc
                .perform(
                        post("/api/v1/posts")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "제목",
                                            "content": "내용"
                                        }
                                        """)
                )
                .andDo(print())
                .andExpect(status().isUnauthorized())
                // 인증은 요청마다 apiKey·accessToken 으로 하므로 세션(JSESSIONID)이 필요 없다
                .andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull());
    }

    @Test
    @DisplayName("글 작성 preflight, 허용한 출처에서 보낸 OPTIONS 요청은 로그인 없이 통과하고 CORS 허용 헤더를 받는다")
    void t22() throws Exception {
        // 브라우저는 다른 출처로 POST 를 보내기 전에, 쿠키·Authorization 없이 OPTIONS 로 먼저 물어본다
        ResultActions resultActions = mvc
                .perform(
                        options("/api/v1/posts")
                                .header("Origin", "http://localhost:3000")
                                .header("Access-Control-Request-Method", "POST")
                                .header("Access-Control-Request-Headers", "Content-Type")
                )
                .andDo(print());

        resultActions
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    @DisplayName("글 작성 preflight, 허용하지 않은 출처면 403")
    void t23() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        options("/api/v1/posts")
                                .header("Origin", "https://evil.example.com")
                                .header("Access-Control-Request-Method", "POST")
                )
                .andDo(print());

        resultActions
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
