package com.back.global.initData;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.domain.post.post.entity.Post;
import com.back.domain.post.post.service.PostService;
import com.back.global.app.AppConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Configuration
@RequiredArgsConstructor
public class BaseInitData {
    @Autowired
    @Lazy
    private BaseInitData self;
    private final PostService postService;
    private final MemberService memberService;

    @Bean
    ApplicationRunner baseInitDataApplicationRunner() {
        return args -> {
            self.work1();
            self.work2();
        };
    }

    // 샘플 회원: 글/댓글보다 먼저 만들어야 작성자로 지정할 수 있다.
    @Transactional
    public void work1() {
        if (memberService.count() > 0) return;

        Member memberSystem = memberService.join("system", "1234", "시스템");
        Member memberAdmin = memberService.join("admin", "1234", "관리자");
        Member memberUser1 = memberService.join("user1", "1234", "유저1");
        Member memberUser2 = memberService.join("user2", "1234", "유저2");
        Member memberUser3 = memberService.join("user3", "1234", "유저3");

        // 개발 편의: 샘플 회원은 "Bearer user1" 처럼 username 을 apiKey 로 쓸 수 있게 한다
        // 운영 서버에서 apiKey 를 짐작할 수 있으면 누구나 샘플 회원으로 요청할 수 있으므로 운영이 아닐 때만 바꾼다
        if (AppConfig.isNotProd()) {
            for (Member member : List.of(memberSystem, memberAdmin, memberUser1, memberUser2, memberUser3)) {
                member.modifyApiKey(member.getUsername());
            }
        }
    }

    // 샘플 글/댓글
    @Transactional
    public void work2() {
        if (postService.count() > 0) return;

        Member memberUser1 = memberService.findByUsername("user1").get();
        Member memberUser2 = memberService.findByUsername("user2").get();
        Member memberUser3 = memberService.findByUsername("user3").get();

        Post post1 = postService.write(memberUser1, "제목 1", "내용 1");
        Post post2 = postService.write(memberUser1, "제목 2", "내용 2");
        Post post3 = postService.write(memberUser2, "제목 3", "내용 3");

        post1.addComment(memberUser1, "댓글 1-1");
        post1.addComment(memberUser1, "댓글 1-2");
        post1.addComment(memberUser2, "댓글 1-3");
        post2.addComment(memberUser3, "댓글 2-1");
        post2.addComment(memberUser3, "댓글 2-2");
    }
}
