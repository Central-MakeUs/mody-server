package cmc.mody.admin.presentation;

import cmc.mody.admin.application.AdminNoticeService;
import cmc.mody.admin.application.AdminSessionService;
import cmc.mody.admin.domain.AdminAccount;
import cmc.mody.common.admin.AdminAccessService;
import cmc.mody.common.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/notices")
public class AdminNoticeController {
    private final AdminNoticeService notices;
    private final AdminAccessService access;

    @GetMapping
    public ApiResponse<AdminNoticeService.Page> list(
        @RequestHeader(value = "X-Admin-Api-Key", required = false) String key,
        @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size) {
        access.validate(key);
        return ApiResponse.ok(notices.list(cursor, size));
    }

    @PostMapping
    public ApiResponse<AdminNoticeService.Item> create(
        @RequestHeader(value = "X-Admin-Api-Key", required = false) String key,
        @RequestBody NoticeRequest request, HttpServletRequest servletRequest) {
        access.validate(key);
        return ApiResponse.ok(notices.create(request.title(), request.content(), actor(servletRequest)));
    }

    @PutMapping("/{noticeId}")
    public ApiResponse<AdminNoticeService.Item> update(
        @RequestHeader(value = "X-Admin-Api-Key", required = false) String key, @PathVariable long noticeId,
        @RequestBody NoticeRequest request, HttpServletRequest servletRequest) {
        access.validate(key);
        return ApiResponse.ok(notices.update(noticeId, request.title(), request.content(), actor(servletRequest)));
    }

    @DeleteMapping("/{noticeId}")
    public ApiResponse<Void> delete(
        @RequestHeader(value = "X-Admin-Api-Key", required = false) String key, @PathVariable long noticeId,
        HttpServletRequest servletRequest) {
        access.validate(key);
        notices.delete(noticeId, actor(servletRequest));
        return ApiResponse.ok();
    }

    private String actor(HttpServletRequest request) {
        return request.getAttribute(AdminSessionService.PRINCIPAL_ATTRIBUTE) instanceof AdminAccount account
            ? account.getEmail() : "machine";
    }

    public record NoticeRequest(String title, String content) { }
}
