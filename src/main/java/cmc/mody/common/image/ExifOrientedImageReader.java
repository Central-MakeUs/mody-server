package cmc.mody.common.image;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * 이미지 바이트를 읽어 EXIF 방향을 적용한 BufferedImage로 만든다.
 * 휴대폰 사진은 픽셀은 가로로 저장하고 EXIF로 회전을 표시하는 경우가 많아, 방향을 적용하지 않으면 앱 화면과 다르게 보인다.
 */
public final class ExifOrientedImageReader {
    private ExifOrientedImageReader() {
    }

    /** 원본 크기로 읽는다. 읽을 수 없는 형식이면 null. */
    public static BufferedImage read(byte[] bytes) throws IOException {
        return read(bytes, 0);
    }

    /**
     * 긴 변이 targetLongEdge의 두 배 이상이면 디코딩 단계에서 픽셀을 건너뛰어(subsampling) 읽는다.
     * 4032×3024 원본을 그대로 디코딩하면 한 장에 수십 MB를 쓴다. 최종 크기의 2배까지만 남겨 메모리를 줄인다.
     * targetLongEdge가 0 이하면 원본 크기.
     */
    public static BufferedImage read(byte[] bytes, int targetLongEdge) throws IOException {
        BufferedImage decoded = decode(bytes, targetLongEdge);
        if (decoded == null) {
            return null;
        }
        return applyOrientation(decoded, readOrientation(bytes));
    }

    private static BufferedImage decode(byte[] bytes, int targetLongEdge) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                return null;
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                ImageReadParam param = reader.getDefaultReadParam();
                int subsampling = subsampling(reader.getWidth(0), reader.getHeight(0), targetLongEdge);
                if (subsampling > 1) {
                    param.setSourceSubsampling(subsampling, subsampling, 0, 0);
                }
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        }
    }

    static int subsampling(int width, int height, int targetLongEdge) {
        if (targetLongEdge <= 0) {
            return 1;
        }
        // 최종 크기의 2배 이상 해상도는 남긴다. 건너뛰기(subsampling)는 계단 현상을 만들어서, 화질을 위해 여유를 둔다.
        return Math.max(1, Math.max(width, height) / (targetLongEdge * 2));
    }

    static int readOrientation(byte[] bytes) {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(bytes));
            ExifIFD0Directory directory = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
            Integer orientation = directory == null ? null : directory.getInteger(ExifIFD0Directory.TAG_ORIENTATION);
            return orientation == null ? 1 : orientation;
        } catch (ImageProcessingException | IOException e) {
            return 1;
        }
    }

    public static BufferedImage applyOrientation(BufferedImage source, int orientation) {
        if (orientation < 2 || orientation > 8) {
            return source;
        }
        boolean swapsDimensions = orientation >= 5;
        int sourceWidth = source.getWidth();
        int sourceHeight = source.getHeight();
        BufferedImage oriented = new BufferedImage(
            swapsDimensions ? sourceHeight : sourceWidth,
            swapsDimensions ? sourceWidth : sourceHeight,
            source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB
        );
        Graphics2D graphics = oriented.createGraphics();
        try {
            graphics.drawImage(source, orientationTransform(orientation, sourceWidth, sourceHeight), null);
        } finally {
            graphics.dispose();
        }
        return oriented;
    }

    /** EXIF 방향값별 변환 행렬(m00, m10, m01, m11, m02, m12). 1과 모르는 값은 그대로 둔다. */
    private static AffineTransform orientationTransform(int orientation, int width, int height) {
        return switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, width, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, width, height);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, height);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, height, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, height, width);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, width);
            default -> new AffineTransform();
        };
    }
}
