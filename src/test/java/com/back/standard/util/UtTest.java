package com.back.standard.util;

import com.back.global.rsData.RsData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// Spring 없이 도는 단위 테스트. Ut 는 Spring 을 몰라도 쓸 수 있어야 한다
public class UtTest {
    @Test
    @DisplayName("Ut.json.toString: RsData 를 API 응답과 같은 JSON 으로 바꾼다")
    void t1() {
        String json = Ut.json.toString(new RsData<Void>("401-1", "로그인 후 이용해주세요."));

        // statusCode 는 @JsonIgnore 라 빠지고, data 는 null 로 들어간다
        assertThat(json).isEqualTo("""
                {"resultCode":"401-1","msg":"로그인 후 이용해주세요.","data":null}""");
    }
}
