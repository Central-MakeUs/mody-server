package cmc.mody.feedback.application.alert;

import cmc.mody.common.alert.ServerErrorAlertSender;
import cmc.mody.feedback.application.event.FeedbackSubmittedEvent;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notification.domain.MemberPushToken;
import cmc.mody.notification.infrastructure.repository.MemberPushTokenRepository;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 의견 저장이 커밋된 뒤에만 Slack으로 알린다. 롤백되면 호출되지 않는다.
 * 전송은 별도 스레드에서 하고, 여기서 난 예외는 이미 저장된 의견 요청을 실패로 바꾸지 않도록 삼킨다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FeedbackAlertListener {
    private final FeedbackAlertProperties properties;
    private final MemberRepository memberRepository;
    private final MemberPushTokenRepository memberPushTokenRepository;
    private final ServerErrorAlertSender sender;
    private final Environment environment;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onFeedbackSubmitted(FeedbackSubmittedEvent event) {
        try {
            if (!properties.isActive()) {
                return;
            }
            String nickname = memberRepository.findById(event.memberId()).map(Member::getNickname).orElse(null);
            String clientPlatform = resolveClientPlatform(event);
            FeedbackAlertMessage.Options options = new FeedbackAlertMessage.Options(
                environmentLabel(), properties.getConsoleBaseUrl(), clientPlatform
            );
            sender.sendPayload(properties.getWebhookUrl(), FeedbackAlertMessage.build(event, nickname, options));
        } catch (RuntimeException exception) {
            log.warn("feedback alert failed feedbackId={} reason={}", event.feedbackId(), exception.toString());
        }
    }

    private String resolveClientPlatform(FeedbackSubmittedEvent event) {
        String parsed = ClientPlatformParser.parseUserAgent(event.userAgent());
        if (parsed != null) {
            return parsed;
        }
        return memberPushTokenRepository
            .findFirstByMemberIdAndEnabledTrueAndDeletedAtIsNullOrderByLastSeenAtDescIdDesc(event.memberId())
            .map(MemberPushToken::getPlatform)
            .map(ClientPlatformParser::fromPushPlatform)
            .orElse(null);
    }

    private String environmentLabel() {
        String[] profiles = environment.getActiveProfiles();
        return profiles.length == 0 ? "local" : String.join(",", Arrays.asList(profiles));
    }
}
