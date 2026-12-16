package com.assetloan.security;

import com.assetloan.config.AppProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Proteksi brute force: setelah N kali gagal login (per kombinasi IP + username) dalam satu
 * jendela waktu, login dikunci sementara. Kunci berdasarkan IP + username supaya penyerang
 * tidak bisa mengunci akun orang lain dari IP berbeda, dan tetap berlaku meski username tidak ada
 * (tidak membocorkan username mana yang valid).
 *
 * <p>Disimpan di memori karena aplikasi berjalan sebagai satu instance. Untuk multi-instance,
 * pindahkan ke penyimpanan bersama (misal Redis).
 */
@Service
public class LoginAttemptService {

    private static final int MAX_TRACKED_KEYS = 10_000;

    private final int maxAttempts;
    private final Duration lockDuration;
    private final Clock clock;
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService(AppProperties properties, Clock clock) {
        this(properties.security().login().maxAttempts(), properties.security().login().lockDuration(), clock);
    }

    LoginAttemptService(int maxAttempts, Duration lockDuration, Clock clock) {
        this.maxAttempts = maxAttempts;
        this.lockDuration = lockDuration;
        this.clock = clock;
    }

    /** Sisa waktu kunci, atau kosong jika boleh mencoba login. */
    public Optional<Duration> lockRemaining(String key) {
        Attempt attempt = attempts.get(key);
        if (attempt == null || attempt.lockedUntil() == null) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (now.isBefore(attempt.lockedUntil())) {
            return Optional.of(Duration.between(now, attempt.lockedUntil()));
        }
        attempts.remove(key, attempt);
        return Optional.empty();
    }

    public void recordFailure(String key) {
        Instant now = clock.instant();
        if (attempts.size() >= MAX_TRACKED_KEYS) {
            evictExpired();
        }
        attempts.compute(key, (ignored, previous) -> {
            Attempt current = (previous == null || previous.isExpired(now, lockDuration))
                    ? new Attempt(0, now, null)
                    : previous;
            int failures = current.failures() + 1;
            Instant lockedUntil = failures >= maxAttempts ? now.plus(lockDuration) : null;
            return new Attempt(failures, current.windowStart(), lockedUntil);
        });
    }

    public void recordSuccess(String key) {
        attempts.remove(key);
    }

    @Scheduled(fixedDelayString = "PT10M")
    public void evictExpired() {
        Instant now = clock.instant();
        attempts.entrySet().removeIf(entry -> entry.getValue().isExpired(now, lockDuration));
    }

    private record Attempt(int failures, Instant windowStart, Instant lockedUntil) {

        boolean isExpired(Instant now, Duration window) {
            if (lockedUntil != null) {
                return !now.isBefore(lockedUntil);
            }
            return now.isAfter(windowStart.plus(window));
        }
    }
}
