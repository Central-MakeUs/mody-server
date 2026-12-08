package cmc.mody.feedback.application.alert;

import cmc.mody.feedback.application.event.FeedbackSubmittedEvent;
import java.util.stream.Collectors;
import org.springframework.util.StringUtils;

/** 의견 접수 Slack 메시지(mrkdwn). 회원이 쓴 내용은 Slack 서식으로 해석되지 않도록 이스케이프한다. */
public final class FeedbackAlertMessage {
    static final String UNKNOWN_NICKNAME = "알 수 없음";
    static final String PROD_EMOJI = ":speech_balloon:";
    static final String TEST_EMOJI = ":test_tube:";

    /** 환경 이름과 운영 콘솔 주소(없으면 링크 생략). */
    public record Options(String environment, String consoleBaseUrl) {
    }

    private FeedbackAlertMessage() {
    }

    public static String build(FeedbackSubmittedEvent event, String nickname, Options options) {
        return """
            %s *[%s] 새 의견이 접수됐어요*
            *유형*: %s
            *보낸 사람*: %s (`%d`)
            %s
            %s""".formatted(
            emoji(options.environment()),
            options.environment(),
            event.feedbackType().label(),
            escape(StringUtils.hasText(nickname) ? nickname : UNKNOWN_NICKNAME),
            event.memberId(),
            quote(event.content()),
            footer(event.feedbackId(), options.consoleBaseUrl())
        );
    }

    /** 실제 사용자 의견(prod)과 테스트 서버 의견을 한눈에 구분한다. */
    private static String emoji(String environment) {
        return environment.contains("prod") ? PROD_EMOJI : TEST_EMOJI;
    }

    private static String quote(String content) {
        return escape(content).lines()
            .map(line -> "> " + line)
            .collect(Collectors.joining("\n"));
    }

    private static String footer(Long feedbackId, String consoleBaseUrl) {
        String text = "의견 ID `%d`".formatted(feedbackId);
        if (!StringUtils.hasText(consoleBaseUrl)) {
            return text;
        }
        String base = consoleBaseUrl.endsWith("/")
            ? consoleBaseUrl.substring(0, consoleBaseUrl.length() - 1)
            : consoleBaseUrl;
        return text + " · <%s/admin/feedbacks|콘솔 의견함>".formatted(base);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
