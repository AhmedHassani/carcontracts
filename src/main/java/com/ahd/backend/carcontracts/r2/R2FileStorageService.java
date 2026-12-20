package com.ahd.backend.carcontracts.r2;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.*;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;

@Slf4j
@Service
@RequiredArgsConstructor
public class R2FileStorageService implements FileStorageService {

    private final S3Client s3;

    @Value("${cloudflare.r2.bucket}")
    private String bucket;

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            MediaType.IMAGE_JPEG_VALUE,
            MediaType.IMAGE_PNG_VALUE,
            "image/webp",
            MediaType.APPLICATION_PDF_VALUE
    );

    private static final Map<String, String> CONTENT_TYPE_TO_EXT = Map.of(
            MediaType.IMAGE_JPEG_VALUE, "jpg",
            MediaType.IMAGE_PNG_VALUE, "png",
            "image/webp", "webp",
            MediaType.APPLICATION_PDF_VALUE, "pdf"
    );

    private static final Set<String> ALLOWED_EXTENSIONS =
            new HashSet<>(CONTENT_TYPE_TO_EXT.values());

    private static final String INVALID_TYPE_MSG =
            "Invalid file type. Allowed types: " + String.join(", ", ALLOWED_EXTENSIONS);

    @Override
    public String upload(MultipartFile file) {
        // log.info("=== Starting R2 Upload ===");
        // log.info("Bucket: {}", bucket);
        // log.info("File name: {}", file.getOriginalFilename());
        // log.info("File size: {} bytes", file.getSize());
        // log.info("Content type: {}", file.getContentType());

        var contentType = Optional.ofNullable(file.getContentType())
                .orElseThrow(() -> {
                    log.error("Missing Content-Type header");
                    return bad("Missing Content-Type header");
                });

        /* 1. Check Content-Type */
        if (!ALLOWED_CONTENT_TYPES.contains(contentType)) {
            log.error("Invalid content type: {}", contentType);
            throw bad(INVALID_TYPE_MSG);
        }

        /* 2. Determine extension */
        var ext = getExtension(file.getOriginalFilename())
                .orElse(CONTENT_TYPE_TO_EXT.get(contentType));
        
        if (ext == null || !ALLOWED_EXTENSIONS.contains(ext)) {
            log.error("Invalid extension: {}", ext);
            throw bad(INVALID_TYPE_MSG);
        }

        /* 3. Generate key */
        var key = UUID.randomUUID() + "." + ext;
            //log.info("Generated key: {}", key);

        /* 4. Upload to R2 */
        try (var in = file.getInputStream()) {
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .contentType(contentType)
                    .build();
            
            //log.info("Uploading to R2 - Bucket: {}, Key: {}", bucket, key);
            
            s3.putObject(putRequest,
                    RequestBody.fromInputStream(in, file.getSize()));
            
            //log.info("✅ File uploaded successfully to R2: {}", key);
            return key;
            
        } catch (IOException ex) {
            log.error("❌ IO Exception during R2 upload", ex);
            throw new UncheckedIOException("Failed to upload file", ex);
        } catch (S3Exception ex) {
            log.error("❌ R2 S3 error during upload");
            log.error("Error message: {}", ex.awsErrorDetails().errorMessage());
            log.error("Error code: {}", ex.awsErrorDetails().errorCode());
            log.error("Status code: {}", ex.statusCode());
            log.error("Request ID: {}", ex.requestId());
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, 
                "Failed to upload file to R2: " + ex.awsErrorDetails().errorMessage());
        } catch (Exception ex) {
            log.error("❌ Unexpected error during R2 upload", ex);
            throw new ResponseStatusException(INTERNAL_SERVER_ERROR, 
                "Failed to upload file to R2: " + ex.getMessage());
        }
    }

    /**
     * Duplicates a stored object and returns the new key, so two records can own their own copy of
     * a picture instead of pointing at the same file. The copy is made inside the bucket, so the
     * bytes never travel through this server. Returns null when there is nothing to copy.
     */
    public String copy(String keyOrUrl) {
        String sourceKey = toKey(keyOrUrl);
        if (sourceKey == null) return null;
        String ext = getExtension(sourceKey).orElse("");
        String newKey = UUID.randomUUID() + (ext.isEmpty() ? "" : "." + ext);
        try {
            s3.copyObject(CopyObjectRequest.builder()
                    .sourceBucket(bucket)
                    .sourceKey(sourceKey)
                    .destinationBucket(bucket)
                    .destinationKey(newKey)
                    .build());
            return newKey;
        } catch (S3Exception ex) {
            log.warn("R2 copy failed for key={} - {}", sourceKey, ex.awsErrorDetails().errorMessage());
            return null;
        } catch (Exception ex) {
            log.warn("R2 copy failed for key={}", sourceKey, ex);
            return null;
        }
    }

    /** The object key, whether a bare key or the stored public URL was given. */
    private static String toKey(String keyOrUrl) {
        if (keyOrUrl == null || keyOrUrl.isBlank()) return null;
        String key = keyOrUrl.trim();
        if (key.contains("://")) {
            String path = key.substring(key.indexOf("://") + 3);
            int slash = path.indexOf('/');
            key = slash >= 0 ? path.substring(slash + 1) : path;
            int q = key.indexOf('?');
            if (q >= 0) key = key.substring(0, q);
        }
        return key.isBlank() ? null : key;
    }

    @Override
    public void delete(String key) {
        if (key == null || key.isBlank()) return;
        // callers store the public URL (https://pub-....r2.dev/<uuid>.jpg); the object key is the last segment.
        // Passing the URL as the key deleted nothing, so files were never removed from storage.
        if (key.contains("://")) {
            String path = key.substring(key.indexOf("://") + 3);
            int slash = path.indexOf('/');
            key = slash >= 0 ? path.substring(slash + 1) : path;
            int q = key.indexOf('?');
            if (q >= 0) key = key.substring(0, q);
            if (key.isBlank()) return;
        }
        try {
            s3.deleteObject(DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build());
            //log.info("File deleted successfully from R2: {}", key);
        } catch (S3Exception ex) {
            log.warn("R2 delete failed for key={} – {}", key, ex.awsErrorDetails().errorMessage());
        }
    }

    private static Optional<String> getExtension(String filename) {
        if (filename == null) return Optional.empty();
        int dot = filename.lastIndexOf('.');
        return (dot >= 0 && dot < filename.length() - 1)
                ? Optional.of(filename.substring(dot + 1).toLowerCase(Locale.ROOT))
                : Optional.empty();
    }

    private static ResponseStatusException bad(String msg) {
        return new ResponseStatusException(BAD_REQUEST, msg);
    }
}