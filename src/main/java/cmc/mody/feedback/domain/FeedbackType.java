package cmc.mody.feedback.domain;

/** 마이페이지 "모디에게 의견 보내기"의 선택지. */
public enum FeedbackType {
    /** 개선했으면 하는 점이 있어요 */
    IMPROVEMENT,
    /** 새로운 기능을 제안하고 싶어요 */
    FEATURE_REQUEST,
    /** 오류가 발생했어요 */
    BUG,
    /** 그 외 의견을 남기고 싶어요 */
    OTHER
}
