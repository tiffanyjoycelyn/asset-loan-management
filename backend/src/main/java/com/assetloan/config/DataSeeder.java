package com.assetloan.config;

import com.assetloan.user.Role;
import com.assetloan.user.User;
import com.assetloan.user.UserRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Membuat akun awal hanya jika tabel users masih kosong. Password TIDAK di-hardcode:
 * diambil dari environment (SEED_ADMIN_PASSWORD / SEED_USER_PASSWORD), atau dibuat acak
 * lalu ditampilkan sekali di log bila tidak di-set. Password disimpan sebagai hash BCrypt.
 */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final String PASSWORD_ALPHABET =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#%*-_";
    private static final int GENERATED_PASSWORD_LENGTH = 16;
    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public DataSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder, AppProperties properties,
                      Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        String adminPassword = resolvePassword(properties.seed().adminPassword(), "SEED_ADMIN_PASSWORD", "admin");
        String userPassword = resolvePassword(properties.seed().userPassword(), "SEED_USER_PASSWORD", "budi & siti");
        LocalDateTime now = LocalDateTime.now(clock);

        userRepository.saveAll(List.of(
                new User("admin", passwordEncoder.encode(adminPassword), "Administrator", Role.ADMIN, now),
                new User("budi", passwordEncoder.encode(userPassword), "Budi Santoso", Role.USER, now),
                new User("siti", passwordEncoder.encode(userPassword), "Siti Rahmawati", Role.USER, now)));
        log.info("Akun awal dibuat: admin (ADMIN), budi (USER), siti (USER)");
    }

    private String resolvePassword(String configured, String envName, String accountLabel) {
        if (configured != null && !configured.isBlank()) {
            if (configured.length() < MIN_PASSWORD_LENGTH) {
                throw new IllegalStateException(envName + " minimal " + MIN_PASSWORD_LENGTH + " karakter.");
            }
            return configured;
        }
        StringBuilder generated = new StringBuilder(GENERATED_PASSWORD_LENGTH);
        for (int i = 0; i < GENERATED_PASSWORD_LENGTH; i++) {
            generated.append(PASSWORD_ALPHABET.charAt(random.nextInt(PASSWORD_ALPHABET.length())));
        }
        log.warn("{} tidak di-set. Password acak untuk akun {}: {}  (hanya ditampilkan sekali, simpan baik-baik)",
                envName, accountLabel, generated);
        return generated.toString();
    }
}
