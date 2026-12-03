package cmc.mody.mypage.application.dto;

import cmc.mody.notification.application.dto.NotificationFlagsCommand;

public record NotificationSettingCommand(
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
