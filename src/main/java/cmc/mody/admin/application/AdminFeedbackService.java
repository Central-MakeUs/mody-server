package cmc.mody.admin.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.feedback.domain.FeedbackType;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** 관리 화면 의견함(LLD-0041). 최신순으로 보고, 유형으로 거를 수 있다. */
@Service
@RequiredArgsConstructor
public class AdminFeedbackService {
    private static final int MAX_SIZE = 100;

    private final NamedParameterJdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public Page list(String type, String cursor, int size) {
        int pageSize = Math.max(1, Math.min(size, MAX_SIZE));
        MapSqlParameterSource params = new MapSqlParameterSource("limit", pageSize + 1);
        List<Item> rows = findFeedbacks(conditions(type, cursor, params), params);
        boolean hasMore = rows.size() > pageSize;
        List<Item> items = hasMore ? rows.subList(0, pageSize) : rows;
        return new Page(items, hasMore ? items.get(items.size() - 1).id() : null, hasMore);
    }

    private StringBuilder conditions(String type, String cursor, MapSqlParameterSource params) {
        StringBuilder where = new StringBuilder("f.deleted_at IS NULL");
        if (StringUtils.hasText(type)) {
            where.append(" AND f.feedback_type = :type");
            params.addValue("type", parseType(type).name());
        }
        if (StringUtils.hasText(cursor)) {
            where.append(" AND f.id < :cursor");
            params.addValue("cursor", parseCursor(cursor));
        }
        return where;
    }

    private List<Item> findFeedbacks(StringBuilder where, MapSqlParameterSource params) {
        return jdbc.query("""
            SELECT f.id, f.member_id, f.feedback_type, f.content, f.created_at, m.nickname, m.status AS member_status
            FROM feedback f
            LEFT JOIN member m ON m.id = f.member_id
            WHERE %s
            ORDER BY f.id DESC
            LIMIT :limit
            """.formatted(where), params, (rs, rowNum) -> new Item(
                String.valueOf(rs.getLong("id")),
                String.valueOf(rs.getLong("member_id")),
                rs.getString("nickname"),
                !"ACTIVE".equals(rs.getString("member_status")),
                rs.getString("feedback_type"),
                rs.getString("content"),
                toLocalDateTime(rs.getTimestamp("created_at"))
            ));
    }

    private FeedbackType parseType(String type) {
        try {
            return FeedbackType.valueOf(type);
        } catch (IllegalArgumentException e) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
    }

    private long parseCursor(String cursor) {
        try {
            return Long.parseLong(cursor);
        } catch (NumberFormatException e) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    public record Item(String id, String memberId, String nickname, boolean memberWithdrawn, String feedbackType,
        String content, LocalDateTime createdAt) { }

    public record Page(List<Item> items, String nextCursor, boolean hasMore) { }
}
