package com.ahd.backend.carcontracts.config;

import com.ahd.backend.carcontracts.appuser.models.AppUser;
import com.ahd.backend.carcontracts.appuser.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Older versions of CompanyService.updateUserInCompany stored employee passwords in plain text.
 * On startup, any password that is not a BCrypt hash is hashed in place, so the user can log in
 * again with the same password and the plain text is gone from the database. Idempotent.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PlaintextPasswordMigration {

    static final Pattern BCRYPT = Pattern.compile("^\\$2[aby]?\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate tx;

    @EventListener(ApplicationReadyEvent.class)
    public void hashPlaintextPasswords() {
        try {
            List<Long> fixed = new ArrayList<>();
            List<Long> blank = new ArrayList<>();
            tx.executeWithoutResult(s -> {
                for (AppUser u : userRepository.findAll()) {
                    String p = u.getPassword();
                    if (p == null || p.isBlank()) {
                        blank.add(u.getId());
                    } else if (!isBcrypt(p)) {
                        u.setPassword(passwordEncoder.encode(p));
                        userRepository.save(u);
                        fixed.add(u.getId());
                    }
                }
            });
            if (!fixed.isEmpty()) {
                log.warn("Password migration: hashed plain-text passwords for user ids {}", fixed);
            } else {
                log.info("Password migration: no plain-text passwords found");
            }
            if (!blank.isEmpty()) {
                log.warn("Password migration: users with an empty password (cannot log in): {}", blank);
            }
        } catch (Exception e) {
            log.error("Password migration failed", e);
        }
    }

    static boolean isBcrypt(String p) {
        return p != null && BCRYPT.matcher(p).matches();
    }
}
