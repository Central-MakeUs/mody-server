package cmc.mody.admin.application.dto;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

/** 저장된 공지 한 건을 대상 기기로 보내는 데 필요한 값. tokenQuery는 targetParams로 대상 토큰을 고른다. */
public record AdminAnnouncementDelivery(
    long announcementId,
    String title,
    String content,
    String tokenQuery,
    MapSqlParameterSource targetParams
) {
}
