package cmc.mody.feedback.application.alert;

import cmc.mody.feedback.application.event.FeedbackSubmittedEvent;
import cmc.mody.feedback.domain.FeedbackType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.util.StringUtils;

/** 의견 접수 Slack Block Kit 메시지. 회원이 쓴 내용은 Slack 서식으로 해석되지 않도록 이스케이프한다. */
public final class FeedbackAlertMessage {
    static final String UNKNOWN_NICKNAME = "알 수 없음";
    static final String UNKNOWN_PLATFORM = "알 수 없음";
    static final String COLOR_BUG = "#DC2626";
    static final String COLOR_FEATURE_REQUEST = "#2563EB";
    static final String COLOR_IMPROVEMENT = "#16A34A";
    static final String COLOR_OTHER = "#6B7280";
    static final String COLOR_NON_PROD = "#F59E0B";
    private static final int MAX_CONTENT_LENGTH = 2900;

    /** 환경 이름, 운영 콘솔 주소(없으면 버튼 생략), 클라이언트 플랫폼·앱 버전(없으면 대체 문구). */
    public record Options(String environment, String consoleBaseUrl, String clientPlatform) {
        public Options(String environment, String consoleBaseUrl) {
            this(environment, consoleBaseUrl, null);
        }
    }

    private FeedbackAlertMessage() {
    }

    public static Map<String, Object> build(FeedbackSubmittedEvent event, String nickname, Options options) {
        String displayNickname = StringUtils.hasText(nickname) ? nickname : UNKNOWN_NICKNAME;
        String displayPlatform = StringUtils.hasText(options.clientPlatform())
            ? options.clientPlatform()
            : UNKNOWN_PLATFORM;
        boolean prod = isProd(options.environment());

        List<Map<String, Object>> blocks = new ArrayList<>();
        blocks.add(headerBlock(event.feedbackType(), options.environment(), prod));
        blocks.add(metaFieldsBlock(event, displayNickname));
        blocks.add(Map.of("type", "divider"));
        blocks.add(contentBlock(event.content()));
        blocks.add(contextBlock(event.feedbackId(), options.environment(), displayPlatform, prod));
        if (StringUtils.hasText(options.consoleBaseUrl())) {
            blocks.add(consoleActionBlock(options.consoleBaseUrl()));
        }

        Map<String, Object> attachment = new LinkedHashMap<>();
        attachment.put("color", color(event.feedbackType(), prod));
        attachment.put("blocks", blocks);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("text", fallbackText(event, displayNickname, options, displayPlatform));
        payload.put("attachments", List.of(attachment));
        return payload;
    }

    private static boolean isProd(String environment) {
        return StringUtils.hasText(environment) && environment.contains("prod");
    }

    private static String color(FeedbackType type, boolean prod) {
        if (!prod) {
            return COLOR_NON_PROD;
        }
        return switch (type) {
            case BUG -> COLOR_BUG;
            case FEATURE_REQUEST -> COLOR_FEATURE_REQUEST;
            case IMPROVEMENT -> COLOR_IMPROVEMENT;
            case OTHER -> COLOR_OTHER;
        };
    }

    private static Map<String, Object> headerBlock(FeedbackType type, String environment, boolean prod) {
        String title = prod
            ? (type == FeedbackType.BUG ? "🚨 새 고객 의견이 접수됐어요" : "💬 새 고객 의견이 접수됐어요")
            : "🧪 [%s] 새 고객 의견이 접수됐어요".formatted(environment);
        return Map.of(
            "type", "header",
            "text", Map.of("type", "plain_text", "text", title, "emoji", true)
        );
    }

    private static Map<String, Object> metaFieldsBlock(FeedbackSubmittedEvent event, String displayNickname) {
        return Map.of(
            "type", "section",
            "fields", List.of(
                Map.of("type", "mrkdwn", "text", "*유형*\n" + event.feedbackType().label()),
                Map.of("type", "mrkdwn", "text",
                    "*보낸 사람*\n%s (`%d`)".formatted(escape(displayNickname), event.memberId()))
            )
        );
    }

    private static Map<String, Object> contentBlock(String content) {
        String escaped = escape(content);
        if (escaped.length() > MAX_CONTENT_LENGTH) {
            escaped = escaped.substring(0, MAX_CONTENT_LENGTH) + "…";
        }
        return Map.of(
            "type", "section",
            "text", Map.of("type", "mrkdwn", "text", escaped)
        );
    }

    private static Map<String, Object> contextBlock(
        Long feedbackId, String environment, String displayPlatform, boolean prod
    ) {
        String text = prod
            ? "<!channel> · 환경: `%s` · 플랫폼: `%s` · 의견 ID: `#%d`".formatted(
                environment, escape(displayPlatform), feedbackId)
            : "환경: `%s` · 플랫폼: `%s` · 의견 ID: `#%d`".formatted(
                environment, escape(displayPlatform), feedbackId);
        return Map.of(
            "type", "context",
            "elements", List.of(
                Map.of("type", "mrkdwn", "text", text)
            )
        );
    }

    private static Map<String, Object> consoleActionBlock(String consoleBaseUrl) {
        String base = consoleBaseUrl.endsWith("/")
            ? consoleBaseUrl.substring(0, consoleBaseUrl.length() - 1)
            : consoleBaseUrl;
        return Map.of(
            "type", "actions",
            "elements", List.of(
                Map.of(
                    "type", "button",
                    "text", Map.of("type", "plain_text", "text", "콘솔 의견함 열기 ↗", "emoji", true),
                    "url", base + "/admin/feedbacks"
                )
            )
        );
    }

    private static String fallbackText(
        FeedbackSubmittedEvent event, String displayNickname, Options options, String displayPlatform
    ) {
        String prefix = isProd(options.environment()) ? "<!channel> " : "";
        return "%s[%s] 새 고객 의견 (%s) · %s (%s)".formatted(
            prefix, options.environment(), event.feedbackType().label(), displayNickname, displayPlatform);
    }

    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
