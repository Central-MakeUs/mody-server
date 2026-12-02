package cmc.mody.feedback.presentation;

import static cmc.mody.docs.ApiDocumentDescriptions.AUTHENTICATED_API;
import static cmc.mody.docs.ApiDocumentUtils.commonResponseFields;
import static com.epages.restdocs.apispec.MockMvcRestDocumentationWrapper.document;
import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cmc.mody.auth.application.token.TokenProvider;
import cmc.mody.auth.presentation.support.CurrentMemberArgumentResolver;
import cmc.mody.common.config.WebConfig;
import cmc.mody.feedback.application.FeedbackService;
import cmc.mody.feedback.application.dto.FeedbackCreateCommand;
import cmc.mody.feedback.application.dto.FeedbackCreateResult;
import com.epages.restdocs.apispec.ResourceSnippetParameters;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.restdocs.AutoConfigureRestDocs;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(FeedbackController.class)
@AutoConfigureRestDocs
@Import(WebConfig.class)
class FeedbackControllerDocsTest {
    private static final String FEEDBACK_DESCRIPTION = """
        마이페이지 "모디에게 의견 보내기"로 의견을 보낸다.

        %s

        내용은 앞뒤 공백을 지우고 저장한다. 보낸 의견은 관리 화면 의견함에서 본다.

        발생 가능한 예외 코드:
        - AUTH401: Authorization 헤더가 없거나 비어있음
        - AUTH402: Bearer 뒤 JWT 값이 비어있음
        - AUTH403: JWT 형식이 올바르지 않거나 refresh token을 사용함
        - AUTH404: 만료된 JWT
        - AUTH405: 지원하지 않는 JWT
        - MEMBER302: 토큰의 회원 id에 해당하는 회원 없음
        - MYPAGE304: 의견 유형이 없거나, 내용이 비었거나 1000자를 넘음
        - COMMON4000: feedbackType이 정의되지 않은 값
        """.formatted(AUTHENTICATED_API);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FeedbackService feedbackService;

    @MockitoBean
    private TokenProvider tokenProvider;

    @TestConfiguration
    static class CurrentMemberTestConfig {
        @Bean
        CurrentMemberArgumentResolver currentMemberArgumentResolver(TokenProvider tokenProvider) {
            return new CurrentMemberArgumentResolver(tokenProvider);
        }
    }

    @Test
    void createFeedback() throws Exception {
        given(tokenProvider.getMemberIdByAccessToken("access-token")).willReturn(1L);
        given(feedbackService.createFeedback(eq(1L), any(FeedbackCreateCommand.class)))
            .willReturn(new FeedbackCreateResult(40L));

        mockMvc.perform(post("/api/v1/mypage/feedbacks")
                .header("Authorization", "Bearer access-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "feedbackType": "IMPROVEMENT",
                      "content": "주간 챌린지 사진을 더 크게 보고 싶어요!"
                    }
                    """))
            .andExpect(status().isCreated())
            .andDo(document("mypage-feedback-create",
                resource(ResourceSnippetParameters.builder()
                    .tag("Mypage")
                    .summary("모디에게 의견 보내기")
                    .description(FEEDBACK_DESCRIPTION)
                    .requestFields(
                        fieldWithPath("feedbackType").type(JsonFieldType.STRING).description("""
                            의견 유형. 필수
                            - IMPROVEMENT: 개선했으면 하는 점이 있어요
                            - FEATURE_REQUEST: 새로운 기능을 제안하고 싶어요
                            - BUG: 오류가 발생했어요
                            - OTHER: 그 외 의견을 남기고 싶어요"""),
                        fieldWithPath("content").type(JsonFieldType.STRING).description("의견 내용. 필수, 1자 이상 1000자 이하")
                    )
                    .responseFields(commonResponseFields(
                        fieldWithPath("result.feedbackId").type(JsonFieldType.NUMBER).description("의견 id")
                    ))
                    .build())
            ));
    }

    @Test
    void createFeedbackRejectsBlankContent() throws Exception {
        given(tokenProvider.getMemberIdByAccessToken("access-token")).willReturn(1L);

        mockMvc.perform(post("/api/v1/mypage/feedbacks")
                .header("Authorization", "Bearer access-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "feedbackType": "BUG",
                      "content": " "
                    }
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("MYPAGE304"));
    }
}
