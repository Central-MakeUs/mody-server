package cmc.mody.record.application.dto;

/** 커서 페이지 요청. 크기가 0 이하면 기본값, 최댓값을 넘으면 최댓값을 쓴다. */
public record CursorRequest(Long cursor, int size) {
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 50;

    public static CursorRequest of(Long cursor, int size) {
        return new CursorRequest(cursor, normalize(size));
    }

    private static int normalize(int size) {
        if (size <= 0) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }
}
