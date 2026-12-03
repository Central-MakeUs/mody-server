package cmc.mody.notice.presentation;

import cmc.mody.auth.presentation.support.CurrentMember;
import cmc.mody.common.api.ApiResponse;
import cmc.mody.notice.application.NoticeService;
import cmc.mody.notice.application.dto.NoticeDetailResult;
import cmc.mody.notice.application.dto.NoticeListResult;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/notices")
public class NoticeController {
    private final NoticeService noticeService;

    @GetMapping
    public ApiResponse<NoticeListResult> getNotices(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @RequestParam(required = false) Long cursor,
        @RequestParam(required = false) Integer size
    ) {
        return ApiResponse.ok(noticeService.getNotices(memberId, cursor, size));
    }

    @GetMapping("/{noticeId}")
    public ApiResponse<NoticeDetailResult> getNotice(
        @Parameter(hidden = true) @CurrentMember Long memberId,
        @PathVariable Long noticeId
    ) {
        return ApiResponse.ok(noticeService.getNotice(memberId, noticeId));
    }
}
