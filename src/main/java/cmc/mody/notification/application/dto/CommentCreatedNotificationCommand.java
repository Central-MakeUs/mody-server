package cmc.mody.notification.application.dto;

import java.time.LocalDate;

/** 댓글 알림 요청. groupId는 댓글이 작성된 그룹이고, 알림을 누르면 그 그룹의 기록 상세로 이동한다(#305). recordDate는 앱이 날짜별 피드로 들어가는 데 쓴다. */
public record CommentCreatedNotificationCommand(
    Long recordId,
    Long groupId,
    Long commentId,
    Long commenterMemberId,
    String nickname,
    LocalDate recordDate
) {
}
