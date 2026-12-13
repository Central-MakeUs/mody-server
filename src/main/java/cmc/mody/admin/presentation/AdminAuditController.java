package cmc.mody.admin.presentation;

import cmc.mody.admin.application.AdminAuditService;
import cmc.mody.admin.application.AdminSessionService;
import cmc.mody.admin.domain.AdminAccount;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/audit-logs")
public class AdminAuditController {
    private final AdminAuditService audit;

    @GetMapping
    public ApiResponse<AdminAuditService.Page> list(
        HttpServletRequest request,
        @RequestParam(required = false) String actor, @RequestParam(required = false) String cursor,
        @RequestParam(defaultValue = "50") int size) {
        AdminAccount account = (AdminAccount) request.getAttribute(AdminSessionService.PRINCIPAL_ATTRIBUTE);
        if (!audit.canView(account)) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }
        return ApiResponse.ok(audit.list(actor, cursor, size));
    }
}
