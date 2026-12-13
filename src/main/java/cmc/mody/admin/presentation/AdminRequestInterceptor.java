package cmc.mody.admin.presentation;

import cmc.mody.admin.application.AdminAuditService;
import cmc.mody.admin.application.AdminSessionService;
import cmc.mody.admin.application.SlackActionAuthenticator;
import cmc.mody.admin.domain.AdminAccount;
import cmc.mody.common.admin.AdminAccessService;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.HandlerInterceptor;

@Slf4j
@RequiredArgsConstructor
public class AdminRequestInterceptor implements HandlerInterceptor {
    private static final String API_PREFIX = "/api/v1/admin/";
    private static final String AUDIT_PAGE = "/admin/audit";
    private static final List<String> AUDITED_QUERY_IDS = List.of(
        "memberId", "groupId", "recordId", "reportId", "groupChallengeId", "globalWeeklyChallengeId");
    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");
    /** Slack 봇이 대신 보내는 신고 처리. 서명 인증만 받고, API 키·세션은 받지 않는다(LLD-0040). */
    static final String SLACK_ACTION_PATH = "/api/v1/admin/slack/";
    private final AdminSessionService sessions;
    private final AdminAccessService access;
    private final AdminAuditService audit;
    private final SlackActionAuthenticator slackActions;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        if (!request.getRequestURI().startsWith(API_PREFIX)) {
            return authorizePage(request);
        }
        if (request.getRequestURI().startsWith(SLACK_ACTION_PATH)) {
            request.setAttribute(AdminSessionService.PRINCIPAL_ATTRIBUTE, slackActions.authenticate(request));
            return true;
        }
        String key = request.getHeader("X-Admin-Api-Key");
        if (key != null) {
            // Machine clients retain their existing contract; a wrong key never falls back to a session.
            access.validate(key);
            return true;
        }
        AdminAccount account = sessions.requireAccount(request);
        if (!READ_METHODS.contains(request.getMethod())) {
            sessions.validateCsrf(request);
            if (!account.getRole().canWrite()) {
                throw new GeneralException(ErrorStatus.FORBIDDEN);
            }
        }
        request.setAttribute(AdminSessionService.PRINCIPAL_ATTRIBUTE, account);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
        Object handler, Exception exception) {
        String method = request.getMethod();
        if ("HEAD".equals(method) || "OPTIONS".equals(method)) {
            return;
        }
        AdminAccount account = (AdminAccount) request.getAttribute(AdminSessionService.PRINCIPAL_ATTRIBUTE);
        String path = request.getRequestURI();
        if (account != null || path.startsWith(API_PREFIX)) {
            log.info("admin operation actor={} method={} path={} status={}",
                account == null ? "machine" : account.getId(), method, path, response.getStatus());
            audit.record(account, method, auditPath(request, path), response.getStatus());
        }
    }

    private String auditPath(HttpServletRequest request, String path) {
        if (!"GET".equals(request.getMethod())) {
            return path;
        }
        StringJoiner query = new StringJoiner("&");
        for (String parameter : AUDITED_QUERY_IDS) {
            String value = request.getParameter(parameter);
            if (value != null && value.matches("[0-9]{1,19}")) {
                query.add(parameter + "=" + value);
            }
        }
        return query.length() == 0 ? path : path + "?" + query;
    }

    private boolean authorizePage(HttpServletRequest request) {
        String path = request.getRequestURI();
        AdminAccount account;
        try {
            account = sessions.requireAccount(request);
        } catch (GeneralException exception) {
            if (AUDIT_PAGE.equals(path)) {
                throw exception;
            }
            return true;
        }
        if (AUDIT_PAGE.equals(path) && !audit.canView(account)) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }
        request.setAttribute(AdminSessionService.PRINCIPAL_ATTRIBUTE, account);
        return true;
    }
}
