package cmc.mody.common.image;

/** 저장소에 써 둔 축소본 두 장의 위치와 크기. 원본 크기도 함께 남긴다. */
public record StoredVariants(
    String thumbnailKey,
    String displayKey,
    long originalBytes,
    long thumbnailBytes,
    long displayBytes
) {
}
