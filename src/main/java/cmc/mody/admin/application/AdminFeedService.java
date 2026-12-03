package cmc.mody.admin.application;

import cmc.mody.admin.application.dto.AdminFeedFilter;
import cmc.mody.common.image.PhotoUrlResolver;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminFeedService {
    private static final Set<String> TYPES = Set.of("MEAL", "EXERCISE", "CHALLENGE");
    private static final Set<String> FILTER_TYPES = Set.of("MEAL", "EXERCISE", "CHALLENGE", "ACTIVITY");
    private static final String ACTIVITY = """
        SELECT r.id, CONCAT('', r.record_type) AS feed_type, r.uploaded_at, r.member_id,
            CASE WHEN m.status = 'ACTIVE' AND m.deleted_at IS NULL THEN m.nickname ELSE '탈퇴한 회원' END AS nickname,
            r.image_key, r.crop_x, r.crop_y, r.crop_width, r.crop_height,
            CASE WHEN r.record_type = 'MEAL' THEN r.menu ELSE r.exercise_name END AS title,
            NULL AS description, r.meal_time, r.exercise_duration_minutes,
            NULL AS group_challenge_id, NULL AS global_weekly_challenge_id, r.group_id AS legacy_group_id,
            EXISTS (SELECT 1 FROM activity_record_group arg WHERE arg.record_id = r.id
                AND arg.group_id = :editableGroup AND arg.status = 'ACTIVE' AND arg.deleted_at IS NULL)
                AS group_record_editable
        FROM activity_record r LEFT JOIN member m ON m.id = r.member_id
        WHERE r.status = 'ACTIVE' AND r.deleted_at IS NULL
        """;
    private static final String PROOF = """
        SELECT r.id, 'CHALLENGE' AS feed_type, r.uploaded_at, r.member_id,
            CASE WHEN m.status = 'ACTIVE' AND m.deleted_at IS NULL THEN m.nickname ELSE '탈퇴한 회원' END AS nickname,
            r.image_key, r.crop_x, r.crop_y, r.crop_width, r.crop_height,
            c.title, c.description, NULL AS meal_time, NULL AS exercise_duration_minutes,
            gc.id AS group_challenge_id, gc.global_weekly_challenge_id, gc.group_id AS legacy_group_id,
            0 AS group_record_editable
        FROM challenge_proof r
        JOIN group_challenge gc ON gc.id = r.group_challenge_id AND gc.status = 'ACTIVE' AND gc.deleted_at IS NULL
        JOIN challenge c ON c.id = gc.challenge_id AND c.status = 'ACTIVE' AND c.deleted_at IS NULL
        LEFT JOIN member m ON m.id = r.member_id
        WHERE r.status = 'ACTIVE' AND r.deleted_at IS NULL
        """;
    private static final String ACTIVE_MAPPING = """
        SELECT 1 FROM activity_record_group arg
        WHERE arg.record_id = r.id AND arg.status = 'ACTIVE' AND arg.deleted_at IS NULL
        """;
    private final NamedParameterJdbcTemplate jdbc;
    private final PhotoUrlResolver photos;
    private final AdminMemberProfiles profiles;

    public Page list(AdminFeedFilter filter, String cursor, int size) {
        FilterQuery query = prepare(filter, cursor, size);
        List<Item> rows = jdbc.query(pageSql(query), query.params(), (rs, n) -> item(rs));
        boolean hasMore = rows.size() > size;
        List<Item> items = hasMore ? rows.subList(0, size) : rows;
        String next = hasMore ? encode(items.get(items.size() - 1)) : null;
        var authors = profiles.load(items.stream().map(item -> Long.valueOf(item.memberId())).toList());
        return new Page(items, next, hasMore, query.from(), query.to(), "Asia/Seoul", authors);
    }

    public Summary summary(AdminFeedFilter filter) {
        FilterQuery query = prepare(filter, null, 1);
        String sql = "SELECT feed_type, COUNT(*) AS amount FROM (" + query.activity()
            + " UNION ALL " + query.proof() + ") feed GROUP BY feed_type";
        var counts = new java.util.HashMap<String, Long>();
        jdbc.query(sql, query.params(), rs -> {
            counts.put(rs.getString("feed_type"), rs.getLong("amount"));
        });
        long meal = counts.getOrDefault("MEAL", 0L), exercise = counts.getOrDefault("EXERCISE", 0L);
        long challenge = counts.getOrDefault("CHALLENGE", 0L);
        return new Summary(meal + exercise + challenge, meal, exercise, challenge,
            query.from(), query.to(), "Asia/Seoul");
    }

    /** Bound each source before UNION: one group-shared activity remains one feed item. */
    private static String pageSql(FilterQuery query) {
        String order = " ORDER BY uploaded_at DESC, feed_type DESC, id DESC LIMIT :limit";
        return "SELECT * FROM (SELECT * FROM (" + query.activity() + order + ") a UNION ALL "
            + "SELECT * FROM (" + query.proof() + order + ") p) feed" + order;
    }

    private FilterQuery prepare(AdminFeedFilter filter, String cursor, int size) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        LocalDate from = filter.from() == null ? today.minusDays(6) : filter.from();
        LocalDate to = filter.to() == null ? today : filter.to();
        validateFilter(filter, from, to, size);
        FeedQueryBuilder query = new FeedQueryBuilder(from, to, size, filter.groupId());
        query.member(filter.memberId());
        Cursor after = decode(cursor);
        query.type(filter.type());
        query.group(filter.groupId());
        query.groupChallenge(filter.groupChallengeId());
        query.globalWeeklyChallenge(filter.globalWeeklyChallengeId());
        query.keyword(filter.keyword());
        query.after(after);
        return query.build();
    }

    private static void validateFilter(AdminFeedFilter filter, LocalDate from, LocalDate to, int size) {
        if (from.isAfter(to) || ChronoUnit.DAYS.between(from, to) > 365 || size < 1 || size > 100
            || (filter.type() != null && !FILTER_TYPES.contains(filter.type()))
            || !isPositiveOrNull(filter.memberId()) || !isPositiveOrNull(filter.groupId())
            || !isPositiveOrNull(filter.groupChallengeId()) || !isPositiveOrNull(filter.globalWeeklyChallengeId())
            || (filter.keyword() != null && filter.keyword().length() > 100) || to.equals(LocalDate.MAX)) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
    }

    private static boolean isPositiveOrNull(Long id) {
        return id == null || id > 0;
    }

    /** 기록(activity)과 챌린지 인증(proof) 두 쿼리에 같은 조건을 순서대로 붙인다. */
    private static final class FeedQueryBuilder {
        private final MapSqlParameterSource params;
        private final LocalDate from;
        private final LocalDate to;
        private String activity;
        private String proof;

        private FeedQueryBuilder(LocalDate from, LocalDate to, int size, Long editableGroupId) {
            this.from = from;
            this.to = to;
            this.params = new MapSqlParameterSource().addValue("from", from.atStartOfDay())
                .addValue("until", to.plusDays(1).atStartOfDay()).addValue("limit", size + 1)
                .addValue("editableGroup", editableGroupId);
            this.activity = ACTIVITY;
            this.proof = PROOF;
        }

        private void member(Long memberId) {
            String common = " AND r.uploaded_at >= :from AND r.uploaded_at < :until";
            if (memberId != null) {
                params.addValue("member", memberId);
                common += " AND r.member_id = :member";
            }
            activity += common;
            proof += common;
        }

        private void type(String type) {
            if (type == null) {
                return;
            }
            params.addValue("type", type);
            if (type.equals("CHALLENGE")) {
                activity += " AND 1 = 0";
            } else if (type.equals("ACTIVITY")) {
                proof += " AND 1 = 0";
            } else {
                activity += " AND r.record_type = :type";
                proof += " AND 1 = 0";
            }
        }

        private void group(Long groupId) {
            if (groupId == null) {
                return;
            }
            params.addValue("group", groupId);
            activity += " AND (EXISTS (" + ACTIVE_MAPPING + " AND arg.group_id = :group)"
                + " OR (r.group_id = :group AND NOT EXISTS (" + ACTIVE_MAPPING + ")))";
            proof += " AND gc.group_id = :group";
        }

        private void groupChallenge(Long groupChallengeId) {
            if (groupChallengeId == null) {
                return;
            }
            params.addValue("challenge", groupChallengeId);
            activity += " AND 1 = 0";
            proof += " AND gc.id = :challenge";
        }

        private void globalWeeklyChallenge(Long globalWeeklyChallengeId) {
            if (globalWeeklyChallengeId == null) {
                return;
            }
            params.addValue("globalChallenge", globalWeeklyChallengeId);
            activity += " AND 1 = 0";
            proof += " AND gc.global_weekly_challenge_id = :globalChallenge";
        }

        private void keyword(String keyword) {
            if (keyword == null || keyword.isBlank()) {
                return;
            }
            params.addValue("search", "%" + keyword.replace("!", "!!").replace("%", "!%")
                .replace("_", "!_") + "%");
            // The same visible author label is searched; deleted members' old nicknames are not exposed.
            String nickname = "CASE WHEN m.status = 'ACTIVE' AND m.deleted_at IS NULL"
                + " THEN m.nickname ELSE '탈퇴한 회원' END";
            activity += " AND (" + nickname + " LIKE :search ESCAPE '!' OR r.menu LIKE :search ESCAPE '!'"
                + " OR r.exercise_name LIKE :search ESCAPE '!')";
            proof += " AND (" + nickname + " LIKE :search ESCAPE '!' OR c.title LIKE :search ESCAPE '!')";
        }

        private void after(Cursor after) {
            if (after == null) {
                return;
            }
            params.addValue("at", after.at()).addValue("afterType", after.type()).addValue("afterId", after.id());
            activity += cursorCondition("CONCAT('', r.record_type)");
            proof += cursorCondition("'CHALLENGE'");
        }

        private FilterQuery build() {
            return new FilterQuery(activity, proof, params, from, to);
        }
    }

    public Detail detail(String type, long id) {
        if (!TYPES.contains(type) || id <= 0) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
        var params = new MapSqlParameterSource("id", id).addValue("type", type).addValue("editableGroup", null);
        String sql = type.equals("CHALLENGE") ? PROOF + " AND r.id = :id"
            : ACTIVITY + " AND r.id = :id AND r.record_type = :type";
        List<Item> found = jdbc.query(sql, params, (rs, n) -> item(rs));
        if (found.isEmpty()) {
            throw new GeneralException(ErrorStatus.NOT_FOUND);
        }
        Item item = found.getFirst();
        String groupsQuery;
        if (type.equals("CHALLENGE")) {
            groupsQuery = "SELECT id, name FROM mody_group WHERE id = :group";
        } else {
            groupsQuery = """
                SELECT DISTINCT g.id, g.name FROM mody_group g
                WHERE (EXISTS (SELECT 1 FROM activity_record_group arg WHERE arg.record_id = :id
                    AND arg.group_id = g.id AND arg.status = 'ACTIVE' AND arg.deleted_at IS NULL)
                    OR (g.id = :group AND NOT EXISTS (SELECT 1 FROM activity_record_group arg
                        WHERE arg.record_id = :id AND arg.status = 'ACTIVE' AND arg.deleted_at IS NULL)))
                """;
        }
        params.addValue("group", item.legacyGroupId() == null ? null : Long.valueOf(item.legacyGroupId()));
        List<Group> groups = jdbc.query(groupsQuery + " AND status = 'ACTIVE' AND deleted_at IS NULL ORDER BY id",
            params, (rs, n) -> new Group(Long.toString(rs.getLong("id")), rs.getString("name")));
        List<Comment> comments = type.equals("CHALLENGE") ? List.of() : comments(id);
        return new Detail(item, groups, comments);
    }

    /** 기록의 댓글을 삭제된 것까지 작성 순으로. 신고 처리 판단에 필요해 삭제 여부와 신고 수를 함께 준다. */
    private List<Comment> comments(long recordId) {
        return jdbc.query("""
            SELECT c.id, c.group_id, g.name AS group_name, c.member_id,
                CASE WHEN m.status = 'ACTIVE' AND m.deleted_at IS NULL THEN m.nickname ELSE '탈퇴한 회원' END
                    AS nickname,
                c.content, c.emoji_id, c.created_at,
                CASE WHEN c.status = 'ACTIVE' AND c.deleted_at IS NULL THEN 0 ELSE 1 END AS removed,
                c.deleted_at,
                (SELECT COUNT(*) FROM comment_report cr WHERE cr.comment_id = c.id
                    AND cr.status = 'ACTIVE' AND cr.deleted_at IS NULL) AS report_count
            FROM record_comment c
            LEFT JOIN member m ON m.id = c.member_id
            LEFT JOIN mody_group g ON g.id = c.group_id
            WHERE c.record_id = :record
            ORDER BY c.created_at, c.id
            LIMIT 500
            """, new MapSqlParameterSource("record", recordId), (rs, n) -> new Comment(
            Long.toString(rs.getLong("id")), Long.toString(rs.getLong("group_id")), rs.getString("group_name"),
            Long.toString(rs.getLong("member_id")), rs.getString("nickname"), rs.getString("content"),
            rs.getString("emoji_id"), rs.getTimestamp("created_at").toLocalDateTime(), rs.getBoolean("removed"),
            rs.getTimestamp("deleted_at") == null ? null : rs.getTimestamp("deleted_at").toLocalDateTime(),
            rs.getLong("report_count")));
    }

    private static String cursorCondition(String typeExpression) {
        return " AND (r.uploaded_at < :at OR (r.uploaded_at = :at AND (" + typeExpression
            + " < :afterType OR (" + typeExpression + " = :afterType AND r.id < :afterId))))";
    }

    private Item item(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Item(Long.toString(rs.getLong("id")), rs.getString("feed_type"),
            rs.getTimestamp("uploaded_at").toLocalDateTime(), Long.toString(rs.getLong("member_id")),
            rs.getString("nickname"), photos.display(rs.getString("image_key")), rs.getString("title"),
            rs.getString("description"), rs.getString("meal_time"),
            (Integer) rs.getObject("exercise_duration_minutes"), stringId(rs.getObject("group_challenge_id")),
            stringId(rs.getObject("global_weekly_challenge_id")), stringId(rs.getObject("legacy_group_id")),
            new Crop(rs.getBigDecimal("crop_x"), rs.getBigDecimal("crop_y"),
                rs.getBigDecimal("crop_width"), rs.getBigDecimal("crop_height")),
            rs.getBoolean("group_record_editable"));
    }

    private static String stringId(Object value) {
        return value == null ? null : value.toString();
    }

    private static Cursor decode(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return null;
        }
        try {
            if (encoded.length() > 256) {
                throw new IllegalArgumentException();
            }
            String decoded = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            String[] parts = decoded.split("\\|", -1);
            if (parts.length != 4 || !parts[0].equals("1") || !TYPES.contains(parts[2])) {
                throw new IllegalArgumentException();
            }
            long id = Long.parseLong(parts[3]);
            if (id <= 0) {
                throw new IllegalArgumentException();
            }
            return new Cursor(LocalDateTime.parse(parts[1]), parts[2], id);
        } catch (RuntimeException exception) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
    }

    private static String encode(Item item) {
        String value = "1|" + item.uploadedAt() + "|" + item.type() + "|" + item.id();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private record Cursor(LocalDateTime at, String type, long id) { }
    private record FilterQuery(String activity, String proof, MapSqlParameterSource params,
        LocalDate from, LocalDate to) { }
    public record Summary(long totalCount, long mealCount, long exerciseCount, long challengeCount,
        LocalDate from, LocalDate to, String timezone) { }
    public record Crop(BigDecimal x, BigDecimal y, BigDecimal width, BigDecimal height) { }
    public record Group(String id, String name) { }
    public record Item(String id, String type, LocalDateTime uploadedAt, String memberId, String nickname,
        String imageUrl, String title, String description, String mealTime, Integer exerciseDurationMinutes,
        String groupChallengeId, String globalWeeklyChallengeId, String legacyGroupId, Crop crop,
        boolean groupRecordEditable) { }
    /** authors: 화면에 나온 작성자의 생년월일과 참여 중인 그룹. 회원 ID 문자열로 찾는다. */
    public record Page(List<Item> items, String nextCursor, boolean hasMore, LocalDate from, LocalDate to,
        String timezone, java.util.Map<String, AdminMemberProfiles.Profile> authors) { }
    /** content가 비어 있으면 emojiId만 있는 이모지 댓글이다. */
    public record Comment(String id, String groupId, String groupName, String memberId, String nickname,
        String content, String emojiId, LocalDateTime createdAt, boolean deleted, LocalDateTime deletedAt,
        long reportCount) { }
    public record Detail(Item item, List<Group> groups, List<Comment> comments) { }
}
