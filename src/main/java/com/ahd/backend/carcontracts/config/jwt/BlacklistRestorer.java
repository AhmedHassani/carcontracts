package com.ahd.backend.carcontracts.config.jwt;

import com.ahd.backend.carcontracts.appuser.repository.UserSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * The token blacklist lives in memory, so a restart forgot every logout and a logged-out token
 * worked again until it expired. On startup, re-blacklist the latest access token of every session
 * that has ended recently (refresh tokens are already rejected because their session is inactive).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BlacklistRestorer {

    private final UserSessionRepository sessions;
    private final TokenBlacklistService blacklist;
    private final JwtTokenProvider jwt;

    @EventListener(ApplicationReadyEvent.class)
    public void restore() {
        try {
            long ttl = jwt.getAccessTokenExpirationMs();
            // a session's access token can be refreshed long after login, so look back as far as a refresh token lives
            LocalDateTime since = LocalDateTime.now().minusNanos(jwt.getRefreshTokenExpirationMs() * 1_000_000L);
            List<String> tokens = sessions.findRevokedAccessTokensSince(since);
            tokens.forEach(t -> blacklist.blacklistToken(t, ttl));
            log.info("Token blacklist restored: {} revoked access tokens", tokens.size());
        } catch (Exception e) {
            log.error("Could not restore token blacklist", e);
        }
    }
}
