package cmc.mody.onboarding.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import cmc.mody.member.domain.Member;
import cmc.mody.member.domain.WeightRecord;
import cmc.mody.member.infrastructure.repository.MemberRepository;
import cmc.mody.member.infrastructure.repository.WeightRecordRepository;
import cmc.mody.notification.application.NotificationPreferenceService;
import cmc.mody.notification.domain.NotificationSetting;
import cmc.mody.onboarding.application.dto.HealthConnectionCommand;
import cmc.mody.onboarding.application.dto.HealthConnectionResult;
import cmc.mody.onboarding.application.dto.NotificationSetupCommand;
import cmc.mody.onboarding.application.dto.NotificationSetupResult;
import cmc.mody.onboarding.application.dto.ProfileSetupCommand;
import cmc.mody.onboarding.application.dto.ProfileSetupResult;
import cmc.mody.onboarding.application.dto.WeightSetupCommand;
import cmc.mody.onboarding.application.dto.WeightSetupResult;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class OnboardingService {
    private final IdGenerator idGenerator;
    private final MemberRepository memberRepository;
    private final WeightRecordRepository weightRecordRepository;
    private final NotificationPreferenceService notificationPreferenceService;

    @Transactional
    public ProfileSetupResult setupProfile(Long memberId, ProfileSetupCommand command) {
        Member member = getMember(memberId);
        member.completeProfile(command.nickname(), command.birthDate(), command.targetWeightKg());
        WeightRecord weightRecord = saveTodayWeight(memberId, command.currentWeightKg(), LocalDate.now());
        saveInitialNotificationSetting(memberId, command);
        saveInitialExerciseSchedules(memberId, command);

        log.info("onboarding profile completed mealSchedules={} exerciseSchedules={}",
            command.mealSchedules().size(), command.exerciseSchedules().size());
        return new ProfileSetupResult(member.getId(), weightRecord.getId(), true);
    }

    @Transactional
    public WeightSetupResult setupWeight(Long memberId, WeightSetupCommand command) {
        Member member = getMember(memberId);
        member.updateTargetWeight(command.targetWeightKg());
        WeightRecord weightRecord = saveTodayWeight(memberId, command.currentWeightKg(), LocalDate.now());
        return WeightSetupResult.from(weightRecord);
    }

    @Transactional
    public NotificationSetupResult setupNotifications(Long memberId, NotificationSetupCommand command) {
        getMember(memberId);
        NotificationSetting notificationSetting = notificationPreferenceService.saveInitialReminderFlags(
            memberId,
            command.toReminderFlagCommand()
        );
        return new NotificationSetupResult(notificationSetting.getId(), command.recordReminderEnabled());
    }

    @Transactional
    public HealthConnectionResult updateHealthConnection(Long memberId, HealthConnectionCommand command) {
        Member member = getMember(memberId);
        member.updateHealthConnection(command.connected());
        return new HealthConnectionResult(command.connected());
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
            .filter(Member::isActive)
            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    /** 온보딩 체중은 오늘 날짜로 남기고, 가장 최근 기록과의 차이를 변화량으로 둔다. */
    private WeightRecord saveTodayWeight(Long memberId, BigDecimal currentWeightKg, LocalDate today) {
        BigDecimal changeFromPreviousKg = weightRecordRepository
            .findTopByMemberIdAndDeletedAtIsNullOrderByRecordedOnDescCreatedAtDesc(memberId)
            .map(previous -> previous.changeTo(currentWeightKg))
            .orElse(BigDecimal.ZERO);
        return weightRecordRepository.save(new WeightRecord(
            idGenerator.nextId(),
            memberId,
            today,
            currentWeightKg,
            changeFromPreviousKg
        ));
    }

    private void saveInitialNotificationSetting(Long memberId, ProfileSetupCommand command) {
        notificationPreferenceService.saveInitialNotificationSetting(
            memberId,
            command.hasMealReminder(),
            command.toMealPreferenceCommands(),
            true,
            null
        );
    }

    private void saveInitialExerciseSchedules(Long memberId, ProfileSetupCommand command) {
        notificationPreferenceService.saveInitialExerciseSchedules(memberId, command.toExercisePreferenceCommands());
    }
}
