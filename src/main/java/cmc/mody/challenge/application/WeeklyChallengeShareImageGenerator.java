package cmc.mody.challenge.application;

import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.image.ExifOrientedImageReader;
import java.awt.BasicStroke;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import org.springframework.stereotype.Component;

@Component
public class WeeklyChallengeShareImageGenerator {
    // 시안(402 x 874) 좌표를 4배로 그린다. 프레임 PNG(1608 x 3496)와 같은 해상도다.
    private static final int SCALE = 4;
    private static final int CANVAS_WIDTH = scaled(402);
    private static final int CANVAS_HEIGHT = scaled(874);
    // 프레임의 투명 영역. 사진을 먼저 채우고 프레임을 덮는다.
    private static final int GRID_X = scaled(18);
    private static final int GRID_Y = scaled(137);
    private static final int GRID_WIDTH = scaled(366);
    private static final int GRID_HEIGHT = scaled(711);
    private static final int GRID_RADIUS = scaled(12.23);
    private static final int MAX_SINGLE_COLUMN_COUNT = 5;
    private static final double MIN_CROP_FRACTION = 0.25;
    // 위쪽 흰 띠의 제목 상자(Figma 154:5458). 상자 가운데를 기준으로 -6.25도 돌린다.
    private static final double TITLE_ANGLE = Math.toRadians(-6.25);
    private static final int TITLE_CENTER_X = scaled(180.7);
    private static final int TITLE_CENTER_Y = scaled(40.44);
    private static final int TITLE_MAX_WIDTH = scaled(332.6);
    private static final int TITLE_MAX_LINES = 2;
    private static final int TITLE_LINE_HEIGHT = scaled(22.4);
    private static final int TITLE_FONT_SIZE = scaled(16);
    private static final int SCRIM_HEIGHT = scaled(93.05);
    private static final int AVATAR_SIZE = scaled(31.02);
    private static final int AVATAR_MARGIN = scaled(16.54);
    private static final int PARTICIPANT_GAP = scaled(4.14);
    private static final int NICKNAME_FONT_SIZE = scaled(14.48);
    private static final int NICKNAME_LINE_HEIGHT = scaled(20.27);
    private static final String IMAGE_FORMAT = "jpg";
    private static final String FONT_PATH = "/fonts/";
    private static final String FRAME_PATH = "/images/weekly-challenge-share-frame.png";
    private static final Color BACKGROUND_COLOR = Color.BLACK;
    private static final Color TITLE_COLOR = new Color(0x2F2F2F);
    private static final Color FALLBACK_AVATAR_COLOR = new Color(255, 231, 86);
    private static final Color AVATAR_BORDER_COLOR = new Color(246, 246, 246);
    private static final Font TITLE_FONT = loadFont("Pretendard-SemiBold.otf", Font.BOLD);
    private static final Font MEDIUM_FONT = loadFont("Pretendard-Medium.otf", Font.PLAIN);
    private static final BufferedImage FRAME_IMAGE = loadFrameImage();

    private static int scaled(int value) {
        return value * SCALE;
    }

    private static int scaled(double value) {
        return (int) Math.round(value * SCALE);
    }

    public byte[] generate(String title, String description, List<ShareImageSource> sources, GridSize gridSize) {
        BufferedImage canvas = new BufferedImage(CANVAS_WIDTH, CANVAS_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = canvas.createGraphics();
        try {
            configure(graphics);
            graphics.setColor(BACKGROUND_COLOR);
            graphics.fillRect(0, 0, CANVAS_WIDTH, CANVAS_HEIGHT);
            List<Rectangle> tiles = tileBounds(sources.size(), gridSize);
            graphics.setClip(new RoundRectangle2D.Double(
                GRID_X, GRID_Y, GRID_WIDTH, GRID_HEIGHT, GRID_RADIUS * 2, GRID_RADIUS * 2));
            drawPhotos(graphics, sources, tiles);
            graphics.setClip(null);
            graphics.drawImage(FRAME_IMAGE, 0, 0, CANVAS_WIDTH, CANVAS_HEIGHT, null);
            drawParticipants(graphics, sources, tiles);
            drawTitle(graphics, title);
            return toJpeg(canvas);
        } finally {
            graphics.dispose();
        }
    }

    /** 5장까지는 한 열로 쌓고, 6장부터는 2열로 채운다. */
    public GridSize calculateGridSize(int imageCount) {
        if (imageCount <= 0) {
            return new GridSize(0, 0);
        }
        if (imageCount <= MAX_SINGLE_COLUMN_COUNT) {
            return new GridSize(imageCount, 1);
        }
        return new GridSize((imageCount + 1) / 2, 2);
    }

    /** 칸 경계는 누적 비율로 계산해 반올림 틈이 생기지 않게 한다. 2열에서 홀수면 마지막 칸이 한 줄을 다 쓴다. */
    List<Rectangle> tileBounds(int count, GridSize gridSize) {
        List<Rectangle> tiles = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            int row = index / gridSize.columns();
            boolean fullRow = gridSize.columns() == 1 || (index == count - 1 && count % 2 == 1);
            int column = fullRow ? 0 : index % gridSize.columns();
            int span = fullRow ? gridSize.columns() : 1;
            int x = GRID_X + column * GRID_WIDTH / gridSize.columns();
            int y = GRID_Y + row * GRID_HEIGHT / gridSize.rows();
            int right = GRID_X + (column + span) * GRID_WIDTH / gridSize.columns();
            int bottom = GRID_Y + (row + 1) * GRID_HEIGHT / gridSize.rows();
            tiles.add(new Rectangle(x, y, right - x, bottom - y));
        }
        return tiles;
    }

    private void configure(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    private void drawPhotos(Graphics2D graphics, List<ShareImageSource> sources, List<Rectangle> tiles) {
        for (int index = 0; index < tiles.size(); index++) {
            Rectangle tile = tiles.get(index);
            ShareImageSource source = sources.get(index);
            double tileRatio = (double) tile.width / tile.height;
            BufferedImage photo = crop(sourceImage(source, tile), source.cropRegion(), tileRatio);
            graphics.drawImage(photo, tile.x, tile.y, tile.width, tile.height, null);
            drawTopScrim(graphics, tile);
        }
    }

    /** 프레임 스티커에 가리지 않게 프레임을 덮은 뒤에 그린다. */
    private void drawParticipants(Graphics2D graphics, List<ShareImageSource> sources, List<Rectangle> tiles) {
        for (int index = 0; index < tiles.size(); index++) {
            drawParticipant(graphics, sources.get(index), tiles.get(index));
        }
    }

    private void drawTitle(Graphics2D graphics, String title) {
        Graphics2D titleGraphics = (Graphics2D) graphics.create();
        try {
            titleGraphics.rotate(TITLE_ANGLE, TITLE_CENTER_X, TITLE_CENTER_Y);
            titleGraphics.setColor(TITLE_COLOR);
            titleGraphics.setFont(TITLE_FONT.deriveFont((float) TITLE_FONT_SIZE));
            String text = (title == null ? "" : title.strip()) + " 챌린지 완료!";
            List<String> lines = wrap(titleGraphics, text, TITLE_MAX_WIDTH, TITLE_MAX_LINES);
            int left = TITLE_CENTER_X - TITLE_MAX_WIDTH / 2;
            int top = TITLE_CENTER_Y - lines.size() * TITLE_LINE_HEIGHT / 2;
            for (int index = 0; index < lines.size(); index++) {
                int baseline = textBaseline(titleGraphics, top + index * TITLE_LINE_HEIGHT, TITLE_LINE_HEIGHT);
                titleGraphics.drawString(lines.get(index), left, baseline);
            }
        } finally {
            titleGraphics.dispose();
        }
    }

    /** 시안처럼 글자 단위로 줄을 나눈다(단어 중간에서도 끊는다). 줄 수를 넘으면 마지막 줄을 말줄임한다. */
    private List<String> wrap(Graphics2D graphics, String text, int maxWidth, int maxLines) {
        List<String> lines = new ArrayList<>();
        String remaining = text;
        while (!remaining.isEmpty() && lines.size() < maxLines - 1) {
            int end = fittingLength(graphics, remaining, maxWidth);
            if (end == remaining.length()) {
                break;
            }
            lines.add(remaining.substring(0, end).stripTrailing());
            remaining = remaining.substring(end);
        }
        lines.add(trimText(graphics, remaining, maxWidth));
        return lines;
    }

    private int fittingLength(Graphics2D graphics, String text, int maxWidth) {
        FontMetrics metrics = graphics.getFontMetrics();
        int end = text.length();
        while (end > 1 && metrics.stringWidth(text.substring(0, end)) > maxWidth) {
            end--;
        }
        return end;
    }

    /** 원본을 다 디코딩하면 한 장에 수십 MB라, 칸을 채울 만큼만 줄여 읽는다. 잘라 둔 영역이 작으면 그만큼 크게 읽는다. */
    private BufferedImage sourceImage(ShareImageSource source, Rectangle tile) {
        double croppedFraction = source.cropRegion() == null ? 1.0 : Math.min(
            source.cropRegion().width().doubleValue(), source.cropRegion().height().doubleValue());
        double fraction = Math.max(MIN_CROP_FRACTION, Math.min(1.0, croppedFraction));
        int targetLongEdge = (int) Math.ceil(Math.max(tile.width, tile.height) / fraction);
        // 읽기 단계는 목표의 2배를 남긴다. 한 열 배치는 칸이 넓어(1464px) 12MP 원본을 그대로 디코딩하므로 절반을 넘겨 칸 크기만 남긴다.
        return readImage(source.imageBytes(), (targetLongEdge + 1) / 2);
    }

    private void drawTopScrim(Graphics2D graphics, Rectangle tile) {
        int height = Math.min(SCRIM_HEIGHT, tile.height);
        graphics.setPaint(new GradientPaint(
            tile.x, tile.y, new Color(0, 0, 0, 153), tile.x, tile.y + height, new Color(0, 0, 0, 0)));
        graphics.fillRect(tile.x, tile.y, tile.width, height);
    }

    private void drawParticipant(Graphics2D graphics, ShareImageSource source, Rectangle tile) {
        int avatarX = tile.x + AVATAR_MARGIN;
        int avatarY = tile.y + AVATAR_MARGIN;
        drawAvatar(graphics, source, avatarX, avatarY);

        graphics.setColor(Color.WHITE);
        graphics.setFont(MEDIUM_FONT.deriveFont((float) NICKNAME_FONT_SIZE));
        String nickname = trimText(
            graphics,
            source.nickname(),
            tile.width - AVATAR_MARGIN * 2 - AVATAR_SIZE - PARTICIPANT_GAP
        );
        graphics.drawString(
            nickname,
            avatarX + AVATAR_SIZE + PARTICIPANT_GAP,
            textBaseline(graphics, avatarY + (AVATAR_SIZE - NICKNAME_LINE_HEIGHT) / 2, NICKNAME_LINE_HEIGHT)
        );
    }

    private void drawAvatar(Graphics2D graphics, ShareImageSource source, int x, int y) {
        Ellipse2D avatar = new Ellipse2D.Double(x, y, AVATAR_SIZE, AVATAR_SIZE);
        Shape previousClip = graphics.getClip();
        byte[] profileBytes = source.profileImageBytes();
        BufferedImage profileImage = profileBytes == null ? null : readImage(profileBytes, AVATAR_SIZE);
        if (profileImage != null) {
            graphics.setClip(avatar);
            graphics.drawImage(cropSquare(profileImage), x, y, AVATAR_SIZE, AVATAR_SIZE, null);
            graphics.setClip(previousClip);
        } else {
            graphics.setColor(FALLBACK_AVATAR_COLOR);
            graphics.fill(avatar);
            graphics.setColor(Color.BLACK);
            graphics.setFont(TITLE_FONT.deriveFont((float) scaled(13)));
            String initial = initial(source.nickname());
            FontMetrics metrics = graphics.getFontMetrics();
            graphics.drawString(
                initial,
                x + (AVATAR_SIZE - metrics.stringWidth(initial)) / 2,
                y + (AVATAR_SIZE + metrics.getAscent()) / 2 - 4
            );
        }
        graphics.setColor(AVATAR_BORDER_COLOR);
        Stroke previousStroke = graphics.getStroke();
        graphics.setStroke(new BasicStroke(0.846f * SCALE));
        graphics.draw(avatar);
        graphics.setStroke(previousStroke);
    }

    BufferedImage readImage(byte[] bytes) {
        return readImage(bytes, 0);
    }

    BufferedImage readImage(byte[] bytes, int targetLongEdge) {
        try {
            BufferedImage image = ExifOrientedImageReader.read(bytes, targetLongEdge);
            if (image == null) {
                throw new GeneralException(ErrorStatus.UPLOAD_STORAGE_OPERATION_FAILED);
            }
            return image;
        } catch (IOException e) {
            throw new GeneralException(ErrorStatus.UPLOAD_STORAGE_OPERATION_FAILED);
        }
    }

    private BufferedImage cropSquare(BufferedImage source) {
        int size = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - size) / 2;
        int y = (source.getHeight() - size) / 2;
        return source.getSubimage(x, y, size, size);
    }

    /** 사용자가 고른 영역(없으면 전체)의 중앙을 칸의 가로세로 비율에 맞게 자른다. */
    private BufferedImage crop(BufferedImage source, ImageCropRegion cropRegion, double targetRatio) {
        BufferedImage selected = select(source, cropRegion);
        int width = selected.getWidth();
        int height = selected.getHeight();
        if ((double) width / height > targetRatio) {
            width = Math.max(1, (int) Math.round(height * targetRatio));
        } else {
            height = Math.max(1, (int) Math.round(width / targetRatio));
        }
        return selected.getSubimage(
            (selected.getWidth() - width) / 2, (selected.getHeight() - height) / 2, width, height);
    }

    private BufferedImage select(BufferedImage source, ImageCropRegion cropRegion) {
        if (cropRegion == null) {
            return source;
        }
        int x = cropRegion.x().multiply(BigDecimal.valueOf(source.getWidth())).intValue();
        int y = cropRegion.y().multiply(BigDecimal.valueOf(source.getHeight())).intValue();
        int width = cropRegion.width().multiply(BigDecimal.valueOf(source.getWidth())).intValue();
        int height = cropRegion.height().multiply(BigDecimal.valueOf(source.getHeight())).intValue();
        if (width <= 0 || height <= 0) {
            return source;
        }
        x = Math.max(0, Math.min(x, source.getWidth() - 1));
        y = Math.max(0, Math.min(y, source.getHeight() - 1));
        width = Math.min(width, source.getWidth() - x);
        height = Math.min(height, source.getHeight() - y);
        return source.getSubimage(x, y, width, height);
    }

    private String trimText(Graphics2D graphics, String value, int maxWidth) {
        String text = value == null || value.isBlank() ? "" : value;
        if (graphics.getFontMetrics().stringWidth(text) <= maxWidth) {
            return text;
        }
        String suffix = "...";
        while (!text.isEmpty() && graphics.getFontMetrics().stringWidth(text + suffix) > maxWidth) {
            text = text.substring(0, text.length() - 1);
        }
        return text + suffix;
    }

    private int textBaseline(Graphics2D graphics, int top, int lineHeight) {
        FontMetrics metrics = graphics.getFontMetrics();
        return top + (lineHeight - metrics.getHeight()) / 2 + metrics.getAscent();
    }

    private String initial(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            return "?";
        }
        return nickname.substring(0, 1);
    }

    private byte[] toJpeg(BufferedImage image) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageWriter writer = ImageIO.getImageWritersByFormatName(IMAGE_FORMAT).next();
            try (ImageOutputStream imageOutput = ImageIO.createImageOutputStream(output)) {
                ImageWriteParam param = writer.getDefaultWriteParam();
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(0.95f);
                writer.setOutput(imageOutput);
                writer.write(null, new IIOImage(image, null, null), param);
            } finally {
                writer.dispose();
            }
            return output.toByteArray();
        } catch (IOException e) {
            throw new GeneralException(ErrorStatus.UPLOAD_STORAGE_OPERATION_FAILED);
        }
    }

    private static Font loadFont(String fileName, int fallbackStyle) {
        String resourcePath = FONT_PATH + fileName;
        try (InputStream inputStream = WeeklyChallengeShareImageGenerator.class.getResourceAsStream(resourcePath)) {
            if (inputStream == null) {
                return new Font(Font.SANS_SERIF, fallbackStyle, 1);
            }
            return Font.createFont(Font.TRUETYPE_FONT, inputStream);
        } catch (java.awt.FontFormatException | IOException e) {
            return new Font(Font.SANS_SERIF, fallbackStyle, 1);
        }
    }

    private static BufferedImage loadFrameImage() {
        try (InputStream inputStream = WeeklyChallengeShareImageGenerator.class.getResourceAsStream(FRAME_PATH)) {
            if (inputStream == null) {
                throw new IllegalStateException("Weekly challenge share image frame is missing.");
            }
            BufferedImage image = ImageIO.read(inputStream);
            if (image == null) {
                throw new IllegalStateException("Weekly challenge share image frame cannot be read.");
            }
            return image;
        } catch (IOException e) {
            throw new IllegalStateException("Weekly challenge share image frame cannot be loaded.", e);
        }
    }

    public record GridSize(int rows, int columns) {
    }

    public record ShareImageSource(
        byte[] imageBytes,
        ImageCropRegion cropRegion,
        String nickname,
        byte[] profileImageBytes
    ) {
    }

    public record ImageCropRegion(BigDecimal x, BigDecimal y, BigDecimal width, BigDecimal height) {
    }
}
