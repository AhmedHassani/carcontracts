package com.ahd.backend.carcontracts.audit.archive;

import com.ahd.backend.carcontracts.audit.model.AuditLog;
import com.ahd.backend.carcontracts.audit.repository.AuditLogRepository;
import com.ahd.backend.carcontracts.audit.util.AuditSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Every quarter, moves the previous quarter's audit_logs rows into a gzip-compressed CSV file
 * on disk (audit.archive.dir), verifies the file, then deletes those rows from the database.
 * On startup it also catches up on any finished quarter still in the database and, once,
 * strips passwords/tokens/images from the rows that remain.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditArchiveService {

    private static final int READ_BATCH = 500;
    private static final int DELETE_BATCH = 1000;
    private static final String SANITIZED_MARKER = ".sanitized-v1";

    private final AuditLogRepository repo;
    private final TransactionTemplate tx;

    @Value("${audit.archive.dir:./audit-archive}")
    private String archiveDir;

    private final AtomicBoolean running = new AtomicBoolean(false);

    /** Runs in the background so it never delays application startup. */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        Thread t = new Thread(() -> {
            archiveCompletedQuarters();
            sanitizeExistingRowsOnce();
        }, "audit-archive-startup");
        t.setDaemon(true);
        t.start();
    }

    /** 02:00 on the 1st of January, April, July and October. */
    @Scheduled(cron = "0 0 2 1 1,4,7,10 *")
    public void scheduledArchive() {
        archiveCompletedQuarters();
    }

    /** Archives every finished quarter that still has rows in the database. */
    public void archiveCompletedQuarters() {
        if (!running.compareAndSet(false, true)) {
            log.info("Audit archive already running, skipping");
            return;
        }
        try {
            LocalDateTime currentQuarterStart = quarterStart(LocalDate.now()).atStartOfDay();
            LocalDateTime oldest = repo.findOldestTimestampBefore(currentQuarterStart);
            if (oldest == null) {
                log.info("Audit archive: nothing older than {}", currentQuarterStart);
                return;
            }
            for (LocalDate q = quarterStart(oldest.toLocalDate());
                 q.atStartOfDay().isBefore(currentQuarterStart);
                 q = q.plusMonths(3)) {
                archiveQuarter(q);
            }
        } catch (Exception e) {
            log.error("Audit archive failed", e);
        } finally {
            running.set(false);
        }
    }

    void archiveQuarter(LocalDate quarterStart) throws IOException {
        LocalDateTime from = quarterStart.atStartOfDay();
        LocalDateTime to = quarterStart.plusMonths(3).atStartOfDay();
        Path dir = Paths.get(archiveDir);
        Files.createDirectories(dir);

        String base = "audit_logs_" + quarterStart.getYear() + "-Q" + quarterOf(quarterStart);
        Path part = dir.resolve(base + ".csv.gz.part");
        List<Long> ids = new ArrayList<>();

        try (Writer w = new BufferedWriter(new OutputStreamWriter(
                new GZIPOutputStream(Files.newOutputStream(part)), StandardCharsets.UTF_8))) {
            AuditCsv.writeHeader(w);
            long afterId = 0;
            while (true) {
                List<AuditLog> batch = repo
                        .findByTimestampGreaterThanEqualAndTimestampLessThanAndIdGreaterThanOrderByIdAsc(
                                from, to, afterId, PageRequest.of(0, READ_BATCH));
                if (batch.isEmpty()) break;
                for (AuditLog a : batch) {
                    AuditCsv.writeRow(w, a);
                    ids.add(a.getId());
                }
                afterId = batch.get(batch.size() - 1).getId();
            }
        }

        if (ids.isEmpty()) {
            Files.deleteIfExists(part);
            return;
        }

        // verify the compressed file is complete before deleting anything
        long records;
        try (Reader r = new BufferedReader(new InputStreamReader(
                new GZIPInputStream(Files.newInputStream(part)), StandardCharsets.UTF_8))) {
            records = AuditCsv.countRecords(r);
        }
        if (records != ids.size() + 1L) {
            log.error("Audit archive {}: verification failed (file {} records, expected {}). Nothing deleted.",
                    base, records, ids.size() + 1L);
            return;
        }

        Path target = uniqueTarget(dir, base);
        Files.move(part, target, StandardCopyOption.ATOMIC_MOVE);

        for (int i = 0; i < ids.size(); i += DELETE_BATCH) {
            List<Long> chunk = ids.subList(i, Math.min(i + DELETE_BATCH, ids.size()));
            tx.executeWithoutResult(s -> repo.deleteAllByIdInBatch(chunk));
        }
        log.info("Audit archive: {} rows from {} to {} saved to {} and removed from the database",
                ids.size(), from, to, target.toAbsolutePath());
    }

    /** One-time pass that strips secrets and binary data from rows already in the database. */
    public void sanitizeExistingRowsOnce() {
        Path marker = Paths.get(archiveDir, SANITIZED_MARKER);
        if (Files.exists(marker)) return;
        try {
            long scanned = 0, changed = 0, afterId = 0;
            while (true) {
                List<AuditLog> batch = repo.findByIdGreaterThanOrderByIdAsc(afterId, PageRequest.of(0, 200));
                if (batch.isEmpty()) break;
                List<AuditLog> dirty = new ArrayList<>();
                for (AuditLog a : batch) {
                    String p = AuditSanitizer.sanitize(a.getParams());
                    String r = AuditSanitizer.sanitize(a.getResult());
                    String e = AuditSanitizer.sanitize(a.getErrorMsg());
                    if (!Objects.equals(p, a.getParams()) || !Objects.equals(r, a.getResult())
                            || !Objects.equals(e, a.getErrorMsg())) {
                        a.setParams(p);
                        a.setResult(r);
                        a.setErrorMsg(e);
                        dirty.add(a);
                    }
                }
                if (!dirty.isEmpty()) tx.executeWithoutResult(s -> repo.saveAll(dirty));
                scanned += batch.size();
                changed += dirty.size();
                afterId = batch.get(batch.size() - 1).getId();
            }
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "sanitized " + LocalDateTime.now() + ", scanned=" + scanned + ", changed=" + changed);
            log.info("Audit cleanup: scanned {} rows, removed secrets/binary data from {}", scanned, changed);
        } catch (Exception e) {
            log.error("Audit cleanup failed (will retry on next startup)", e);
        }
    }

    static LocalDate quarterStart(LocalDate d) {
        int firstMonth = ((d.getMonthValue() - 1) / 3) * 3 + 1;
        return LocalDate.of(d.getYear(), firstMonth, 1);
    }

    static int quarterOf(LocalDate d) {
        return (d.getMonthValue() - 1) / 3 + 1;
    }

    /** Never overwrite an existing archive (a re-run may only contain the rows left in the DB). */
    private static Path uniqueTarget(Path dir, String base) {
        Path p = dir.resolve(base + ".csv.gz");
        for (int n = 2; Files.exists(p); n++) {
            p = dir.resolve(base + "_" + n + ".csv.gz");
        }
        return p;
    }
}
