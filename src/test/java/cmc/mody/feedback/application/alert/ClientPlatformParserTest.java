package cmc.mody.feedback.application.alert;

import static org.assertj.core.api.Assertions.assertThat;

import cmc.mody.notification.domain.PushPlatform;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClientPlatformParserTest {
    @Test
    @DisplayName("iOS 실제 User-Agent에서 플랫폼과 앱 버전을 추출한다.")
    void parsesIosWithVersion() {
        String ua = "Mody/1.2.2 (com.jagsim.mody; build:2; iOS 27.2.1) Alamofire/5.12.2";
        assertThat(ClientPlatformParser.parseUserAgent(ua)).isEqualTo("iOS 1.2.2");
    }

    @Test
    @DisplayName("버전이 없는 iOS User-Agent는 iOS만 반환한다.")
    void parsesIosWithoutVersion() {
        assertThat(ClientPlatformParser.parseUserAgent("Alamofire/5.12.2")).isEqualTo("iOS");
    }

    @Test
    @DisplayName("현재 Android 기본 User-Agent(okhttp)는 Android를 반환한다.")
    void parsesAndroidOkhttpWithoutVersion() {
        assertThat(ClientPlatformParser.parseUserAgent("okhttp/4.12.0")).isEqualTo("Android");
    }

    @Test
    @DisplayName("추후 Android User-Agent에 앱 버전이 포함되면 함께 추출한다.")
    void parsesAndroidWithVersion() {
        String ua = "Mody-Android/1.3.0 (Android 15) okhttp/4.12.0";
        assertThat(ClientPlatformParser.parseUserAgent(ua)).isEqualTo("Android 1.3.0");
    }

    @Test
    @DisplayName("User-Agent가 없거나 알 수 없으면 fallback 푸시 토큰 플랫폼을 사용한다.")
    void fallsBackToPushPlatform() {
        assertThat(ClientPlatformParser.resolve(null, PushPlatform.IOS)).isEqualTo("iOS");
        assertThat(ClientPlatformParser.resolve("curl/8.7.1", PushPlatform.ANDROID)).isEqualTo("Android");
        assertThat(ClientPlatformParser.resolve("   ", null)).isNull();
    }
}
