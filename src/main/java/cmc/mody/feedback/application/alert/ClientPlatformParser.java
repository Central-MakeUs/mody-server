package cmc.mody.feedback.application.alert;

import cmc.mody.notification.domain.PushPlatform;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.util.StringUtils;

/** 요청 User-Agent 또는 최근 활성 푸시 토큰 플랫폼으로 클라이언트 플랫폼·앱 버전을 판별한다. */
public final class ClientPlatformParser {
    private static final Pattern IOS_VERSION_PATTERN = Pattern.compile("(?i)\\bMody/([\\d.]+)");
    private static final Pattern ANDROID_VERSION_PATTERN = Pattern.compile("(?i)\\bMody(?:-Android)?/([\\d.]+)");

    private ClientPlatformParser() {
    }

    public static String resolve(String userAgent, PushPlatform fallbackPlatform) {
        String parsed = parseUserAgent(userAgent);
        return parsed != null ? parsed : fromPushPlatform(fallbackPlatform);
    }

    public static String parseUserAgent(String userAgent) {
        if (!StringUtils.hasText(userAgent)) {
            return null;
        }
        String lower = userAgent.toLowerCase(Locale.ROOT);
        if (isAndroid(lower)) {
            return formatWithVersion("Android", userAgent, ANDROID_VERSION_PATTERN);
        }
        if (isIos(lower)) {
            return formatWithVersion("iOS", userAgent, IOS_VERSION_PATTERN);
        }
        return null;
    }

    public static String fromPushPlatform(PushPlatform platform) {
        if (platform == null) {
            return null;
        }
        return switch (platform) {
            case IOS -> "iOS";
            case ANDROID -> "Android";
        };
    }

    private static boolean isAndroid(String lowerUserAgent) {
        return lowerUserAgent.contains("android") || lowerUserAgent.contains("okhttp/");
    }

    private static boolean isIos(String lowerUserAgent) {
        return lowerUserAgent.contains("ios")
            || lowerUserAgent.contains("iphone")
            || lowerUserAgent.contains("ipad")
            || lowerUserAgent.contains("cfnetwork")
            || lowerUserAgent.contains("alamofire");
    }

    private static String formatWithVersion(String platform, String userAgent, Pattern versionPattern) {
        Matcher matcher = versionPattern.matcher(userAgent);
        return matcher.find() ? platform + " " + matcher.group(1) : platform;
    }
}
