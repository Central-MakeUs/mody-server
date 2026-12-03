package cmc.mody.onboarding.application.dto;

import cmc.mody.notification.application.dto.NotificationFlagsCommand;

public record NotificationSetupCommand(
    boolean recordReminderEnabled,
    boolean commentNotificationEnabled,
    boolean challengeNotificationEnabled
) {
    public NotificationFlagsCommand toReminderFlagCommand() {
        return new NotificationFlagsCommand(
            recordReminderEnabled,
            commentNotificationEnabled,
            challengeNotificationEnabled
        );
    }
}
