package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.NotificationPreferenceService;

public record NotificationSettingCommand(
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
