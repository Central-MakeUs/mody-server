package cmc.mody.admin.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.notice.domain.Notice;
import cmc.mody.notice.infrastructure.repository.NoticeRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리 화면 공지사항 작성·수정·삭제(LLD-0041). 앱에는 삭제되지 않은 공지만 최신순으로 보인다. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminNoticeService {
    private static final int MAX_SIZE = 100;

    private final NoticeRepository noticeRepository;
    private final IdGenerator idGenerator;

    @Transactional(readOnly = true)
    public Page list(String cursor, int size) {
        int pageSize = Math.max(1, Math.min(size, MAX_SIZE));
        PageRequest page = PageRequest.of(0, pageSize + 1);
        List<Notice> notices = cursor == null || cursor.isBlank()
            ? noticeRepository.findByDeletedAtIsNullOrderByIdDesc(page)
            : noticeRepository.findByDeletedAtIsNullAndIdLessThanOrderByIdDesc(parseCursor(cursor), page);
        boolean hasMore = notices.size() > pageSize;
        List<Notice> items = hasMore ? notices.subList(0, pageSize) : notices;
        String nextCursor = hasMore ? String.valueOf(items.get(items.size() - 1).getId()) : null;
        return new Page(items.stream().map(Item::from).toList(), nextCursor, hasMore);
    }

    @Transactional
    public Item create(String title, String content, String actor) {
        String[] values = validate(title, content);
        Notice notice = noticeRepository.save(new Notice(idGenerator.nextId(), values[0], values[1], actor));
        log.info("notice created noticeId={} actor={}", notice.getId(), actor);
        return Item.from(notice);
    }

    @Transactional
    public Item update(long noticeId, String title, String content, String actor) {
        String[] values = validate(title, content);
        Notice notice = get(noticeId);
        notice.update(values[0], values[1], actor);
        log.info("notice updated noticeId={} actor={}", noticeId, actor);
        return Item.from(notice);
    }

    @Transactional
    public void delete(long noticeId, String actor) {
        get(noticeId).delete();
        log.info("notice deleted noticeId={} actor={}", noticeId, actor);
    }

    private Notice get(long noticeId) {
        return noticeRepository.findByIdAndDeletedAtIsNull(noticeId)
            .orElseThrow(() -> new GeneralException(ErrorStatus.NOTICE_NOT_FOUND));
    }

    private String[] validate(String title, String content) {
        String trimmedTitle = title == null ? "" : title.strip();
        String trimmedContent = content == null ? "" : content.strip();
        if (trimmedTitle.isEmpty() || trimmedTitle.length() > Notice.TITLE_MAX_LENGTH
            || trimmedContent.isEmpty() || trimmedContent.length() > Notice.CONTENT_MAX_LENGTH) {
            throw new GeneralException(ErrorStatus.ADMIN_NOTICE_INVALID);
        }
        return new String[] {trimmedTitle, trimmedContent};
    }

    private long parseCursor(String cursor) {
        try {
            return Long.parseLong(cursor);
        } catch (NumberFormatException e) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
    }

    public record Item(String id, String title, String content, LocalDateTime publishedAt, String createdBy,
        LocalDateTime updatedAt, String updatedBy) {
        static Item from(Notice notice) {
            return new Item(String.valueOf(notice.getId()), notice.getTitle(), notice.getContent(),
                notice.getCreatedAt(), notice.getCreatedBy(), notice.getUpdatedAt(), notice.getUpdatedBy());
        }
    }

    public record Page(List<Item> items, String nextCursor, boolean hasMore) { }
}
