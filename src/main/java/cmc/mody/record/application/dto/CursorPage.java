package cmc.mody.record.application.dto;

import java.util.List;
import java.util.function.Function;

/** 요청 크기보다 하나 더 조회한 결과를 페이지와 다음 커서로 나눈다. */
public record CursorPage<T>(List<T> items, Long nextCursor, boolean hasNext) {
    public static <T> CursorPage<T> of(List<T> fetched, int size, Function<T, Long> idOf) {
        boolean hasNext = fetched.size() > size;
        List<T> items = hasNext ? fetched.subList(0, size) : fetched;
        Long nextCursor = hasNext ? idOf.apply(items.get(items.size() - 1)) : null;
        return new CursorPage<>(items, nextCursor, hasNext);
    }

    public <R> CursorPage<R> map(Function<T, R> mapper) {
        return new CursorPage<>(items.stream().map(mapper).toList(), nextCursor, hasNext);
    }
}
