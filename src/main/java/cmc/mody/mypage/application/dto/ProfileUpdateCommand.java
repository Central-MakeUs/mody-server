package cmc.mody.mypage.application.dto;

import java.time.LocalDate;

/** imageKey가 null이면 이미지를 그대로 두고, 빈 문자열이면 이미지를 지운다. */
public record ProfileUpdateCommand(String nickname, LocalDate birthDate, String imageKey) {
    public boolean hasImageChange() {
        return imageKey != null;
    }
}
