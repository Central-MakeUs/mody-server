package cmc.mody.auth.application.oauth;

import cmc.mody.auth.domain.RefreshToken;
import cmc.mody.auth.infrastructure.repository.RefreshTokenRepository;
import cmc.mody.common.api.exception.GeneralException;
import cmc.mody.common.api.status.ErrorStatus;
import cmc.mody.common.id.IdGenerator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {
    private final IdGenerator idGenerator;
    private final RefreshTokenRepository refreshTokenRepository;

    /** 회원의 기존 토큰과 같은 값의 토큰을 모두 지우고 새 토큰 하나만 남긴다. */
    @Transactional
    public void replace(Long memberId, String refreshToken) {
        deleteMemberTokens(memberId);
        findTokens(refreshToken).forEach(RefreshToken::delete);
        refreshTokenRepository.save(new RefreshToken(idGenerator.nextId(), memberId, refreshToken));
    }

    @Transactional
    public void validate(Long memberId, String refreshToken) {
        getActiveRefreshTokenOrThrow(refreshToken).validateOwnedBy(memberId);
    }

    @Transactional
    public void delete(Long memberId, String refreshToken) {
        RefreshToken token = getActiveRefreshTokenOrThrow(refreshToken);
        token.validateOwnedBy(memberId);
        token.delete();
    }

    private void deleteMemberTokens(Long memberId) {
        refreshTokenRepository.findAllByMemberIdAndDeletedAtIsNullOrderByIdAsc(memberId)
            .forEach(RefreshToken::delete);
    }

    /** 같은 값의 토큰이 여러 개면 가장 최근 것만 남기고 나머지는 지운다. */
    private RefreshToken getActiveRefreshTokenOrThrow(String refreshToken) {
        validateNotBlank(refreshToken);
        List<RefreshToken> tokens = findTokens(refreshToken);
        if (tokens.isEmpty()) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }
        tokens.stream()
            .skip(1)
            .forEach(RefreshToken::delete);
        return tokens.get(0);
    }

    private List<RefreshToken> findTokens(String refreshToken) {
        return refreshTokenRepository.findAllByTokenAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(refreshToken);
    }

    private void validateNotBlank(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new GeneralException(ErrorStatus.INVALID_REFRESH_TOKEN);
        }
    }
}
