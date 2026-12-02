package cmc.mody.admin.application.dto;

import cmc.mody.admin.application.AdminAnnouncementService.Target;

/** 공지 푸시 발송 요청. 같은 idempotencyKey로 다시 보내면 처음 결과를 돌려준다. */
public record AdminAnnouncementSendCommand(
    Target target,
    String title,
    String content,
    boolean allowQuietHours,
    String idempotencyKey
) {
}
