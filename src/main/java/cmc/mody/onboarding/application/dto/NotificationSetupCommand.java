package cmc.mody.onboarding.application.dto;

import cmc.mody.notification.application.NotificationPreferenceService;

public record NotificationSetupCommand(
    boolean recordReminderEnabled,
    boolean commentNotificationEnabled,
    boolean challengeNotificationEnabled
) {
    public NotificationPreferenceService.ReminderFlagCommand toReminderFlagCommand() {
        return new NotificationPreferenceService.ReminderFlagCommand(
            recordReminderEnabled,
            commentNotificationEnabled,
            challengeNotificationEnabled
        );
    }
}
