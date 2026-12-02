package cmc.mody.notification.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notification.application.dto.NotificationListResult;
import cmc.mody.notification.application.dto.NotificationResult;
import cmc.mody.notification.application.dto.UnreadExistsResult;
import cmc.mody.notification.domain.Notification;
import cmc.mody.notification.infrastructure.repository.NotificationRepository;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 50;

    private final MemberRepository memberRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationLinkResolver linkResolver;

    @Transactional
    public NotificationListResult getNotifications(Long memberId, Long cursor, int size, boolean allRead) {
        getMember(memberId);
        if (allRead) {
            notificationRepository.markAllUnreadAsRead(memberId, LocalDateTime.now());
        }
        int pageSize = normalizeSize(size);
        List<Notification> notifications = notificationRepository
            .findByReceiverMemberIdByCursor(memberId, cursor, PageRequest.of(0, pageSize + 1));
        return toListResult(notifications, pageSize);
    }

    @Transactional(readOnly = true)
    public UnreadExistsResult hasUnreadNotification(Long memberId) {
        getMember(memberId);
        return new UnreadExistsResult(notificationRepository.existsUnreadByReceiverMemberId(memberId));
    }

    @Transactional
    public void readNotification(Long memberId, Long notificationId) {
        getMember(memberId);
        getReceivedNotification(memberId, notificationId).markAsRead(LocalDateTime.now());
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    private Notification getReceivedNotification(Long memberId, Long notificationId) {
        return notificationRepository.findByIdAndDeletedAtIsNull(notificationId)
            .filter(notification -> notification.isReceivedBy(memberId))
            .orElseThrow(() -> new GeneralException(ErrorStatus.NOTIFICATION_NOT_FOUND));
    }

    /** 한 개 더 조회한 결과로 다음 페이지 여부를 판단한다. */
    private NotificationListResult toListResult(List<Notification> notifications, int pageSize) {
        boolean hasNext = notifications.size() > pageSize;
        List<Notification> page = hasNext ? notifications.subList(0, pageSize) : notifications;
        List<NotificationResult> results = page.stream()
            .map(notification -> NotificationResult.from(notification, linkResolver))
            .toList();
        Long nextCursor = hasNext ? page.get(page.size() - 1).getId() : null;
        return new NotificationListResult(results, nextCursor, hasNext);
    }

    private int normalizeSize(int size) {
        if (size <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
