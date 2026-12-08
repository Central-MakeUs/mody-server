package cmc.mody.feedback.domain;

/** 마이페이지 "모디에게 의견 보내기"의 선택지. */
public enum FeedbackType {
    IMPROVEMENT("개선했으면 하는 점이 있어요"),
    FEATURE_REQUEST("새로운 기능을 제안하고 싶어요"),
    BUG("오류가 발생했어요"),
    OTHER("그 외 의견을 남기고 싶어요");

    private final String label;

    FeedbackType(String label) {
        this.label = label;
    }

    /** 앱 선택지에 보이는 문구. */
    public String label() {
        return label;
    }
}
