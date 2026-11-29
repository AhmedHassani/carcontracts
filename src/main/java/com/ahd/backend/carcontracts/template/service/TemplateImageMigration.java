package com.ahd.backend.carcontracts.template.service;

import com.ahd.backend.carcontracts.r2.R2FileStorageService;
import com.ahd.backend.carcontracts.r2.R2UrlService;
import com.ahd.backend.carcontracts.template.model.Template;
import com.ahd.backend.carcontracts.template.model.TemplateField;
import com.ahd.backend.carcontracts.template.repository.TemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Templates used to store images as base64 data URIs inside template_field (src and value), which made
 * every template load and every contract print transfer megabytes. On startup, upload each such image
 * to R2 once and replace the data URI with its public URL. Images that cannot be uploaded are left as is.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TemplateImageMigration {

    private static final Map<String, String> EXT = Map.of(
            "image/png", "png", "image/jpeg", "jpg", "image/jpg", "jpg", "image/webp", "webp");

    private final TemplateRepository templateRepository;
    private final R2FileStorageService storage;
    private final R2UrlService urls;
    private final TransactionTemplate tx;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        Thread t = new Thread(this::migrateAll, "template-image-migration");
        t.setDaemon(true);
        t.start();
    }

    public void migrateAll() {
        try {
            List<Long> ids = tx.execute(s -> templateRepository.findAll().stream().map(Template::getId).toList());
            int moved = 0, skipped = 0;
            for (Long id : ids == null ? List.<Long>of() : ids) {
                int[] r = tx.execute(s -> migrateTemplate(id));
                if (r != null) {
                    moved += r[0];
                    skipped += r[1];
                }
            }
            if (moved > 0 || skipped > 0) {
                log.info("Template images: moved {} base64 images to R2, left {} unchanged", moved, skipped);
            } else {
                log.info("Template images: no base64 images found");
            }
        } catch (Exception e) {
            log.error("Template image migration failed (will retry on next startup)", e);
        }
    }

    private int[] migrateTemplate(Long id) {
        Template t = templateRepository.findById(id).orElse(null);
        if (t == null || t.getFields() == null) return new int[]{0, 0};
        int moved = 0, skipped = 0;
        for (TemplateField f : t.getFields()) {
            String dataUri = isDataUri(f.getSrc()) ? f.getSrc() : isDataUri(f.getValue()) ? f.getValue() : null;
            if (dataUri == null) continue;
            try {
                String url = upload(dataUri);
                if (isDataUri(f.getSrc())) f.setSrc(url);
                if (isDataUri(f.getValue())) f.setValue(url);
                moved++;
            } catch (Exception e) {
                log.warn("Template {} field {}: image left as base64 ({})", id, f.getId(), e.getMessage());
                skipped++;
            }
        }
        return new int[]{moved, skipped};
    }

    static boolean isDataUri(String s) {
        return s != null && s.startsWith("data:image/") && s.contains(";base64,");
    }

    private String upload(String dataUri) {
        int comma = dataUri.indexOf(',');
        String contentType = dataUri.substring(5, dataUri.indexOf(';')).toLowerCase();
        String ext = EXT.get(contentType);
        if (ext == null) throw new IllegalArgumentException("unsupported type " + contentType);
        if (contentType.equals("image/jpg")) contentType = "image/jpeg";
        byte[] bytes = Base64.getMimeDecoder().decode(dataUri.substring(comma + 1));
        String key = storage.upload(new BytesFile(bytes, contentType, "template-image." + ext));
        return urls.getImageUrl(key);
    }

    /** Minimal in-memory MultipartFile for re-uploading decoded images. */
    private record BytesFile(byte[] bytes, String contentType, String name) implements MultipartFile {
        @Override public String getName() { return "file"; }
        @Override public String getOriginalFilename() { return name; }
        @Override public String getContentType() { return contentType; }
        @Override public boolean isEmpty() { return bytes.length == 0; }
        @Override public long getSize() { return bytes.length; }
        @Override public byte[] getBytes() { return bytes; }
        @Override public InputStream getInputStream() { return new ByteArrayInputStream(bytes); }
        @Override public void transferTo(File dest) throws java.io.IOException { Files.write(dest.toPath(), bytes); }
    }
}
