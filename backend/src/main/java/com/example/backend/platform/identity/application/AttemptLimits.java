package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.AttemptKind;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.domain.TooManyRequestsException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class AttemptLimits {

    private static final Logger LOG = LoggerFactory.getLogger(AttemptLimits.class);

    private final LimitedAttempts attempts;
    private final Clock clock;

    public AttemptLimits(LimitedAttempts attempts, Clock clock) {
        this.attempts = attempts;
        this.clock = clock;
    }

    @Transactional
    public void admit(AttemptKind kind, String account, String clientAddress) {
        String key = accountKey(account);
        attempts.lock(kind, key, clientAddress);
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime since = now.minus(kind.window());
        if (!kind.allowsAnother(
                attempts.countByAccount(kind, key, since), attempts.countByClientAddress(kind, clientAddress, since))) {
            LOG.info("refused {} from {}: too many attempts", kind, clientAddress);
            throw new TooManyRequestsException("too many attempts; try again later", kind.window());
        }
        LOG.info("{} from {}", kind, clientAddress);
        attempts.deleteBefore(now.minus(AttemptKind.LONGEST_WINDOW));
        attempts.add(kind, key, clientAddress, now);
    }

    @Transactional
    public void forget(AttemptKind kind, String account) {
        attempts.forget(kind, accountKey(account));
    }

    private static String accountKey(String account) {
        return account.strip().toLowerCase(Locale.ROOT);
    }
}
