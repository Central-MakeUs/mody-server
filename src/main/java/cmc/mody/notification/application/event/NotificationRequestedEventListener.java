package cmc.mody.notification.application.event;

import cmc.mody.common.id.IdGenerator;
import cmc.mody.notification.application.NotificationDispatchProperties;
import cmc.mody.notification.application.NotificationLinkResolver;
import cmc.mody.notification.application.NotificationPayload;
import cmc.mody.notification.application.NotificationRecipientResolver;
import cmc.mody.notification.application.NotificationTemplate;
import cmc.mody.notification.application.NotificationTemplateRenderer;
import cmc.mody.notification.domain.Notification;
import cmc.mody.notification.domain.NotificationType;
import cmc.mody.notification.infrastructure.repository.NotificationRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NotificationRequestedEventListener {
    private final IdGenerator idGenerator;
    private final NotificationDispatchProperties dispatchProperties;
    private final NotificationRecipientResolver recipientResolver;
    private final NotificationTemplateRenderer templateRenderer;
    private final NotificationLinkResolver linkResolver;
    private final NotificationRepository notificationRepository;

    public NotificationRequestedEventListener(
        IdGenerator idGenerator,
        NotificationDispatchProperties dispatchProperties,
        NotificationRecipientResolver recipientResolver,
        NotificationTemplateRenderer templateRenderer,
        NotificationLinkResolver linkResolver,
        NotificationRepository notificationRepository
    ) {
        this.idGenerator = idGenerator;
        this.dispatchProperties = dispatchProperties;
        this.recipientResolver = recipientResolver;
        this.templateRenderer = templateRenderer;
        this.linkResolver = linkResolver;
        this.notificationRepository = notificationRepository;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void handleTransactional(NotificationRequestedEvent event) {
        createNotifications(event);
    }

    void createNotifications(NotificationRequestedEvent event) {
        List<Long> receiverMemberIds = recipientResolver.resolve(event);
        if (receiverMemberIds.isEmpty()) {
            return;
        }

        NotificationTemplate template = templateRenderer.render(event.type(), event.payload());
        LocalDateTime scheduledAt = event.scheduledAt() == null ? LocalDateTime.now() : event.scheduledAt();
        for (Long receiverMemberId : receiverMemberIds) {
            saveIfNotDuplicated(event, receiverMemberId, template, scheduledAt);
        }
    }

    private void saveIfNotDuplicated(
        NotificationRequestedEvent event,
        Long receiverMemberId,
        NotificationTemplate template,
        LocalDateTime scheduledAt
    ) {
        LocalDate today = LocalDate.now();
        String dedupeKey = NotificationDedupeKey.create(event, receiverMemberId, today);
        if (isDuplicated(event, receiverMemberId, dedupeKey, today)) {
            return;
        }

        notificationRepository.insertIfDedupeKeyAbsent(
            idGenerator.nextId(),
            receiverMemberId,
            event.type().name(),
            template.title(),
            template.content(),
            event.imageKey(),
            event.referenceType(),
            event.referenceId(),
            linkResolver.resolve(event),
            scheduledAt,
            dispatchProperties.getMaxRetry(),
            dedupeKey
        );
    }

    /** 같은 키가 있거나, 콕 찌르기는 예전 형식 키로 같은 그룹에 이미 보냈으면 중복이다. */
    private boolean isDuplicated(
        NotificationRequestedEvent event,
        Long receiverMemberId,
        String dedupeKey,
        LocalDate today
    ) {
        if (notificationRepository.existsByDedupeKeyAndDeletedAtIsNull(dedupeKey)) {
            return true;
        }
        if (event.type() != NotificationType.BUDDY_NUDGE) {
            return false;
        }
        return notificationRepository.existsByDedupeKeyAndReferenceIdAndDeletedAtIsNull(
            NotificationDedupeKey.legacyBuddyNudge(event, receiverMemberId, today),
            NotificationPayload.requireLong(event.payload(), "groupId")
        );
    }
}
