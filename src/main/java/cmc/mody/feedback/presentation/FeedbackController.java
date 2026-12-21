package cmc.mody.feedback.presentation;

import cmc.mody.auth.presentation.support.CurrentMember;
import cmc.mody.common.api.ApiResponse;
import cmc.mody.feedback.application.FeedbackService;
import cmc.mody.feedback.application.dto.FeedbackCreateCommand;
import cmc.mody.feedback.application.dto.FeedbackCreateResult;
import cmc.mody.feedback.domain.FeedbackType;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/mypage/feedbacks")
public class FeedbackController {
    private final FeedbackService feedbackService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<FeedbackCreateResult> createFeedback(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent,
        @Valid @RequestBody FeedbackCreateRequest request
    ) {
        return ApiResponse.created(feedbackService.createFeedback(
            memberId,
            new FeedbackCreateCommand(request.feedbackType(), request.content(), userAgent)
        ));
    }

    public record FeedbackCreateRequest(
        @NotNull(message = "의견 유형은 필수입니다.")
        FeedbackType feedbackType,
        @NotBlank(message = "의견 내용을 입력해주세요.")
        @Size(max = 1000, message = "의견은 1000자 이하로 입력해주세요.")
        String content
    ) {
    }
}
