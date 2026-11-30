package cmc.mody.challenge.application;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.challenge.application.StepChallengeService.StepRecordUpsertCommand;
import cmc.mody.challenge.domain.GroupChallenge;
import cmc.mody.challenge.domain.GroupChallengeStatus;
import cmc.mody.challenge.infrastructure.repository.GroupChallengeRepository;
import cmc.mody.challenge.infrastructure.repository.StepRecordRepository;
import cmc.mody.grouping.domain.GroupMember;
import cmc.mody.grouping.domain.ModyGroup;
import cmc.mody.grouping.infrastructure.repository.GroupMemberRepository;
import cmc.mody.grouping.infrastructure.repository.ModyGroupRepository;
import cmc.mody.member.domain.Member;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.notification.domain.NotificationType;
import cmc.mody.notification.infrastructure.repository.NotificationRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** 여러 그룹원이 동시에 걸음 수를 저장해도 완료와 다음 챌린지 시작은 한 번만 일어난다. 실제 커밋이 필요하다. */
@SpringBootTest
class StepChallengeCompletionConcurrencyTest {
    private static final long GROUP_ID = 9_820_000L;
    private static final List<Long> MEMBER_IDS = List.of(9_820_001L, 9_820_002L, 9_820_003L, 9_820_004L);

    @Autowired private StepChallengeService stepChallengeService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private ModyGroupRepository modyGroupRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private GroupChallengeRepository groupChallengeRepository;
    @Autowired private StepRecordRepository stepRecordRepository;
    @Autowired private NotificationRepository notificationRepository;

    @AfterEach
    void cleanup() {
        notificationRepository.deleteAll(notifications());
        stepRecordRepository.deleteAll(stepRecordRepository.findAll().stream()
            .filter(record -> MEMBER_IDS.contains(record.getMemberId()))
            .toList());
        groupChallengeRepository.deleteAll(groupChallengeRepository.findByGroupIdAndDeletedAtIsNull(GROUP_ID));
        groupMemberRepository.deleteAllById(MEMBER_IDS.stream().map(id -> id + 100).toList());
        modyGroupRepository.deleteById(GROUP_ID);
        memberRepository.deleteAllById(MEMBER_IDS);
    }

    @RepeatedTest(5)
    @DisplayName("합계로만 목표를 넘는 저장이 동시에 들어와도 한 번 완료하고 다음 챌린지를 하나만 시작한다.")
    void completeOnlyOnce() throws Exception {
        modyGroupRepository.save(new ModyGroup(GROUP_ID, "CONC2345", "동시성"));
        for (Long memberId : MEMBER_IDS) {
            memberRepository.save(new Member(memberId, "회원", LocalDate.of(2000, 1, 1), BigDecimal.valueOf(60)));
            groupMemberRepository.save(new GroupMember(memberId + 100, memberId, GROUP_ID, LocalDateTime.now()));
        }
        stepChallengeService.initializeDefaultStepChallenge(GROUP_ID);

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(MEMBER_IDS.size());
        try {
            // 서울-인천 목표 150,000보. 네 명이 모두 저장해야 넘는다.
            List<Future<?>> futures = MEMBER_IDS.stream()
                .<Future<?>>map(memberId -> pool.submit(() -> {
                    start.await();
                    return stepChallengeService.upsertDailyStepRecord(
                        memberId, GROUP_ID, new StepRecordUpsertCommand(LocalDate.now(), 40_000));
                }))
                .toList();
            start.countDown();
            for (Future<?> future : futures) {
                future.get(20, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(groupChallengeRepository.findByGroupIdAndDeletedAtIsNull(GROUP_ID))
            .extracting(GroupChallenge::getGroupChallengeStatus)
            .containsExactlyInAnyOrder(GroupChallengeStatus.COMPLETED, GroupChallengeStatus.IN_PROGRESS);
        assertThat(notifications())
            .extracting(notification -> notification.getReceiverMemberId())
            .containsExactlyInAnyOrderElementsOf(MEMBER_IDS);
    }

    private List<cmc.mody.notification.domain.Notification> notifications() {
        return notificationRepository.findAll().stream()
            .filter(notification -> notification.getNotificationType() == NotificationType.STEP_CHALLENGE_COMPLETED)
            .filter(notification -> MEMBER_IDS.contains(notification.getReceiverMemberId()))
            .toList();
    }
}
