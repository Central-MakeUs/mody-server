package cmc.mody.notification.application;

import cmc.mody.common.id.IdGenerator;
import cmc.mody.notification.application.dto.ExerciseReminderCommand;
import cmc.mody.notification.application.dto.ExerciseReminderResult;
import cmc.mody.notification.application.dto.ExerciseReminderUpdateResult;
import cmc.mody.notification.application.dto.MealReminderCommand;
import cmc.mody.notification.application.dto.MealReminderResult;
import cmc.mody.notification.application.dto.NotificationFlagsCommand;
import cmc.mody.notification.application.dto.NotificationPreferenceResult;
import cmc.mody.notification.domain.ExerciseSchedule;
import cmc.mody.notification.domain.MealType;
import cmc.mody.notification.domain.NotificationSetting;
import cmc.mody.notification.infrastructure.repository.ExerciseScheduleRepository;
import cmc.mody.notification.infrastructure.repository.NotificationSettingRepository;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationPreferenceService {
    private final IdGenerator idGenerator;
    private final NotificationSettingRepository notificationSettingRepository;
    private final ExerciseScheduleRepository exerciseScheduleRepository;

    public NotificationPreferenceResult getPreferences(Long memberId) {
        NotificationSetting notificationSetting = notificationSettingRepository
            .findFirstByMemberIdAndDeletedAtIsNullOrderByIdDesc(memberId)
            .orElse(null);
        List<ExerciseReminderResult> exerciseSchedules = findExerciseSchedules(memberId);

        if (notificationSetting == null) {
            return NotificationPreferenceResult.defaults(exerciseSchedules);
        }
        return NotificationPreferenceResult.from(notificationSetting, exerciseSchedules);
    }

    public NotificationPreferenceResult updateReminderFlags(Long memberId, NotificationFlagsCommand command) {
        NotificationSetting saved = saveReminderFlags(memberId, command);
        return NotificationPreferenceResult.from(saved, findExerciseSchedules(memberId));
    }

    public NotificationSetting saveInitialReminderFlags(Long memberId, NotificationFlagsCommand command) {
        return saveReminderFlags(memberId, command);
    }

    /** 기록 알림 하나로 식사·운동 알림을 함께 켜고 끈다. */
    private NotificationSetting saveReminderFlags(Long memberId, NotificationFlagsCommand command) {
        NotificationSetting notificationSetting = getOrCreateNotificationSetting(memberId);
        notificationSetting.updateReminderFlags(
            command.recordReminderEnabled(),
            command.recordReminderEnabled(),
            command.commentNotificationEnabled(),
            command.challengeNotificationEnabled()
        );
        return notificationSettingRepository.save(notificationSetting);
    }

    public NotificationPreferenceResult updateMealTimes(Long memberId, List<MealReminderCommand> mealSchedules) {
        NotificationSetting notificationSetting = getOrCreateNotificationSetting(memberId);
        notificationSetting.updateMealTimes(
            findMealTime(mealSchedules, MealType.BREAKFAST),
            findMealTime(mealSchedules, MealType.LUNCH),
            findMealTime(mealSchedules, MealType.DINNER)
        );
        NotificationSetting saved = notificationSettingRepository.save(notificationSetting);
        return NotificationPreferenceResult.from(saved, findExerciseSchedules(memberId));
    }

    public ExerciseReminderUpdateResult updateExerciseSchedules(
        Long memberId,
        List<ExerciseReminderCommand> exerciseSchedules
    ) {
        exerciseScheduleRepository.findByMemberIdAndDeletedAtIsNull(memberId)
            .forEach(ExerciseSchedule::delete);

        List<ExerciseSchedule> savedSchedules = exerciseSchedules.stream()
            .map(schedule -> exerciseScheduleRepository.save(new ExerciseSchedule(
                idGenerator.nextId(),
                memberId,
                schedule.dayOfWeek(),
                schedule.time()
            )))
            .toList();
        return new ExerciseReminderUpdateResult(toSortedResults(savedSchedules));
    }

    public NotificationSetting saveInitialNotificationSetting(
        Long memberId,
        boolean mealReminderEnabled,
        List<MealReminderCommand> mealSchedules,
        boolean exerciseReminderEnabled,
        LocalTime exerciseReminderTime
    ) {
        NotificationSetting notificationSetting = getOrCreateNotificationSetting(memberId);
        notificationSetting.updateMealReminder(
            mealReminderEnabled,
            findMealTime(mealSchedules, MealType.BREAKFAST),
            findMealTime(mealSchedules, MealType.LUNCH),
            findMealTime(mealSchedules, MealType.DINNER)
        );
        notificationSetting.updateExerciseReminder(exerciseReminderEnabled, exerciseReminderTime);
        return notificationSettingRepository.save(notificationSetting);
    }

    public ExerciseReminderUpdateResult saveInitialExerciseSchedules(
        Long memberId,
        List<ExerciseReminderCommand> exerciseSchedules
    ) {
        return updateExerciseSchedules(memberId, exerciseSchedules);
    }

    private NotificationSetting getOrCreateNotificationSetting(Long memberId) {
        return notificationSettingRepository
            .findFirstByMemberIdAndDeletedAtIsNullOrderByIdDesc(memberId)
            .orElseGet(() -> new NotificationSetting(idGenerator.nextId(), memberId));
    }

    private LocalTime findMealTime(List<MealReminderCommand> mealSchedules, MealType mealType) {
        return mealSchedules.stream()
            .filter(schedule -> schedule.mealType() == mealType)
            .findFirst()
            .filter(schedule -> !schedule.skipped())
            .map(MealReminderCommand::time)
            .orElse(null);
    }

    private List<ExerciseReminderResult> findExerciseSchedules(Long memberId) {
        return toSortedResults(exerciseScheduleRepository.findByMemberIdAndDeletedAtIsNull(memberId));
    }

    /** 월요일부터, 같은 요일은 이른 시각부터 정렬한다. */
    private List<ExerciseReminderResult> toSortedResults(List<ExerciseSchedule> schedules) {
        return schedules.stream()
            .map(ExerciseReminderResult::from)
            .sorted(Comparator
                .comparing((ExerciseReminderResult schedule) -> schedule.dayOfWeek().getValue())
                .thenComparing(ExerciseReminderResult::time))
            .toList();
    }
}
