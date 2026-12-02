package cmc.mody.notification.application.dto;

/** 그룹원 콕 찌르기 알림 요청. date는 중복 방지 키에 쓰는 KST 날짜 문자열이다. */
public record BuddyNudgeNotificationCommand(
    Long groupId,
    Long senderMemberId,
    String senderNickname,
    Long receiverMemberId,
    String date
) {
}
