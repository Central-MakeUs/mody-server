package cmc.mody.feedback.application.alert;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/** 의견 접수 Slack 알림 설정. 기본값은 꺼짐이다. */
@Getter
@Setter
@ConfigurationProperties(prefix = "feedback-alert.slack")
public class FeedbackAlertProperties {
    private boolean enabled = false;
    private String webhookUrl = "";
    /** 콘솔 링크 앞부분(예: https://prod-mody.shop). 비어 있으면 링크를 넣지 않는다. */
    private String consoleBaseUrl = "";

    public boolean isActive() {
        return enabled && StringUtils.hasText(webhookUrl);
    }
}
