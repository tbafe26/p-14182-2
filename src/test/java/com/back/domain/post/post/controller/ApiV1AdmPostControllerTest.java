package com.back.domain.post.post.controller;

import com.back.domain.member.member.service.MemberService;
import com.back.domain.post.post.service.PostService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class ApiV1AdmPostControllerTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private PostService postService;
    @Autowired
    private MemberService memberService;

    @Test
    @DisplayName("글 통계")
    void t1() throws Exception {
        String adminApiKey = memberService.findByUsername("admin").get().getApiKey();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/adm/posts/count")
                                .header("Authorization", "Bearer " + adminApiKey)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1AdmPostController.class))
                .andExpect(handler().methodName("count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.all").value(postService.count()));
    }

    @Test
    @DisplayName("글 통계, 관리자가 아니면 403-3")
    void t2() throws Exception {
        String user1ApiKey = memberService.findByUsername("user1").get().getApiKey();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/adm/posts/count")
                                .header("Authorization", "Bearer " + user1ApiKey)
                )
                .andDo(print());

        // Spring Security 가 인가에서 막아 컨트롤러까지 오지 않는다
        resultActions
                .andExpect(result -> assertThat(result.getHandler()).isNull())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.resultCode").value("403-3"))
                .andExpect(jsonPath("$.msg").value("관리자만 이용할 수 있습니다."));
    }
}
