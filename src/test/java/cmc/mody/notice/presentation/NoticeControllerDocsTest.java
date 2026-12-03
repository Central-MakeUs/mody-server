package cmc.mody.notice.presentation;

import static cmc.mody.docs.ApiDocumentDescriptions.AUTHENTICATED_API;
import static cmc.mody.docs.ApiDocumentUtils.commonResponseFields;
import static com.epages.restdocs.apispec.MockMvcRestDocumentationWrapper.document;
import static com.epages.restdocs.apispec.ResourceDocumentation.resource;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cmc.mody.auth.application.token.TokenProvider;
import cmc.mody.auth.presentation.support.CurrentMemberArgumentResolver;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.config.WebConfig;
import cmc.mody.notice.application.NoticeService;
import cmc.mody.notice.application.dto.NoticeDetailResult;
import cmc.mody.notice.application.dto.NoticeListResult;
import cmc.mody.notice.application.dto.NoticeSummaryResult;
import com.epages.restdocs.apispec.ResourceSnippetParameters;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.restdocs.AutoConfigureRestDocs;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(NoticeController.class)
@AutoConfigureRestDocs
@Import(WebConfig.class)
class NoticeControllerDocsTest {
    private static final String NOTICE_DESCRIPTION = """
        마이페이지 공지사항을 조회한다.

        %s

        공지사항은 관리 화면에서 등록하며, 게시일(publishedAt)은 등록 시각이다. 최신순으로 정렬한다.

        발생 가능한 예외 코드:
        - AUTH401: Authorization 헤더가 없거나 비어있음
        - AUTH402: Bearer 뒤 JWT 값이 비어있음
        - AUTH403: JWT 형식이 올바르지 않거나 refresh token을 사용함
        - AUTH404: 만료된 JWT
        - AUTH405: 지원하지 않는 JWT
        - MEMBER302: 토큰의 회원 id에 해당하는 회원 없음
        - NOTICE302: 공지사항 없음 또는 삭제됨 (상세 조회)
        """.formatted(AUTHENTICATED_API);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NoticeService noticeService;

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
    void getNotices() throws Exception {
        given(tokenProvider.getMemberIdByAccessToken("access-token")).willReturn(1L);
        given(noticeService.getNotices(1L, null, 20)).willReturn(new NoticeListResult(
            List.of(
                new NoticeSummaryResult(30L, "서비스 이용약관 개정 안내", LocalDateTime.of(2026, 11, 20, 10, 0)),
                new NoticeSummaryResult(29L, "v.2.3.0 업데이트 안내", LocalDateTime.of(2026, 11, 20, 9, 0))
            ),
            29L,
            true
        ));

        mockMvc.perform(get("/api/v1/notices")
                .header("Authorization", "Bearer access-token")
                .param("size", "20"))
            .andExpect(status().isOk())
            .andDo(document("notice-list",
                resource(ResourceSnippetParameters.builder()
                    .tag("Notice")
                    .summary("공지사항 목록 조회")
                    .description(NOTICE_DESCRIPTION)
                    .queryParameters(
                        parameterWithName("cursor").description("이전 응답의 nextCursor. 첫 페이지는 생략").optional(),
                        parameterWithName("size").description("페이지 크기. 기본 20, 최대 50").optional()
                    )
                    .responseFields(commonResponseFields(
                        fieldWithPath("result.notices[].noticeId").type(JsonFieldType.NUMBER).description("공지사항 id"),
                        fieldWithPath("result.notices[].title").type(JsonFieldType.STRING).description("제목"),
                        fieldWithPath("result.notices[].publishedAt").type(JsonFieldType.STRING)
                            .description("게시 시각(KST), yyyy-MM-dd'T'HH:mm:ss"),
                        fieldWithPath("result.nextCursor").type(JsonFieldType.NUMBER)
                            .description("다음 페이지 커서. 마지막 페이지면 null").optional(),
                        fieldWithPath("result.hasNext").type(JsonFieldType.BOOLEAN).description("다음 페이지 여부")
                    ))
                    .build())
            ));
    }

    @Test
    void getNotice() throws Exception {
        given(tokenProvider.getMemberIdByAccessToken("access-token")).willReturn(1L);
        given(noticeService.getNotice(1L, 30L)).willReturn(new NoticeDetailResult(
            30L,
            "서비스 이용약관 개정 안내",
            "안녕하세요, 모디 팀입니다.\n더 나은 서비스 제공을 위해 이용약관이 아래와 같이 개정될 예정입니다.",
            LocalDateTime.of(2026, 11, 20, 10, 0)
        ));

        mockMvc.perform(get("/api/v1/notices/{noticeId}", 30L)
                .header("Authorization", "Bearer access-token"))
            .andExpect(status().isOk())
            .andDo(document("notice-detail",
                resource(ResourceSnippetParameters.builder()
                    .tag("Notice")
                    .summary("공지사항 상세 조회")
                    .description(NOTICE_DESCRIPTION)
                    .pathParameters(parameterWithName("noticeId").description("공지사항 id"))
                    .responseFields(commonResponseFields(
                        fieldWithPath("result.noticeId").type(JsonFieldType.NUMBER).description("공지사항 id"),
                        fieldWithPath("result.title").type(JsonFieldType.STRING).description("제목"),
                        fieldWithPath("result.content").type(JsonFieldType.STRING)
                            .description("본문. 줄바꿈(\\n)을 그대로 보여준다"),
                        fieldWithPath("result.publishedAt").type(JsonFieldType.STRING)
                            .description("게시 시각(KST), yyyy-MM-dd'T'HH:mm:ss")
                    ))
                    .build())
            ));
    }

    @Test
    void getMissingNotice() throws Exception {
        given(tokenProvider.getMemberIdByAccessToken("access-token")).willReturn(1L);
        willThrow(new GeneralException(ErrorStatus.NOTICE_NOT_FOUND)).given(noticeService).getNotice(1L, 99L);

        mockMvc.perform(get("/api/v1/notices/{noticeId}", 99L)
                .header("Authorization", "Bearer access-token"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("NOTICE302"));
    }
}
