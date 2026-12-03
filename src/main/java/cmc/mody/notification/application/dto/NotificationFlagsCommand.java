package cmc.mody.notification.application.dto;

public record NotificationFlagsCommand(
    boolean recordReminderEnabled,
    boolean commentNotificationEnabled,
    boolean challengeNotificationEnabled
) {
}
