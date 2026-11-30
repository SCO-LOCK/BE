package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaFile;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaFileRepository;
import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Slf4j
@Service
public class CriteriaFileService {

    private static final long MB = 1024L * 1024;
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "txt", "text/plain", "md", "text/markdown", "pdf", "application/pdf",
            "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png");

    private final CriteriaFileRepository repository;
    private final S3Client s3;
    private final String bucket;

    public CriteriaFileService(CriteriaFileRepository repository, @Lazy S3Client s3,
                               @Value("${app.s3.bucket}") String bucket) {
        this.repository = repository;
        this.s3 = s3;
        this.bucket = bucket;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void store(CriteriaVersion version, List<MultipartFile> files) {
        if (files.size() > 10) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
        if (files.stream().mapToLong(MultipartFile::getSize).sum() > 30 * MB) {
            throw new GeneralException(ErrorStatus.CONTENT_TOO_LARGE);
        }

        List<CriteriaFile> attachments = files.stream()
                .map(file -> metadata(version, file))
                .toList();
        if (!StringUtils.hasText(bucket)) {
            throw new IllegalStateException("S3_BUCKET is required for criteria file uploads");
        }

        List<String> attemptedKeys = new ArrayList<>();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    attemptedKeys.forEach(CriteriaFileService.this::deleteAfterRollback);
                }
            }
        });
        for (int i = 0; i < files.size(); i++) {
            CriteriaFile attachment = attachments.get(i);
            String key = attachment.getStorageKey();
            try (InputStream stream = files.get(i).getInputStream()) {
                attemptedKeys.add(key);
                PutObjectRequest request = PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .contentType(attachment.getMimeType())
                        .build();
                s3.putObject(request, RequestBody.fromInputStream(stream, attachment.getFileSizeBytes()));
            } catch (IOException e) {
                throw new UncheckedIOException("Could not read criteria file", e);
            }
        }
        repository.saveAll(attachments);
    }

    private CriteriaFile metadata(CriteriaVersion version, MultipartFile file) {
        String filename = file.getOriginalFilename();
        if (filename != null) {
            filename = StringUtils.getFilename(filename.replace('\\', '/'));
        }
        if (!StringUtils.hasText(filename) || filename.length() > 255 || file.isEmpty()) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
        String extension = StringUtils.getFilenameExtension(filename.toLowerCase(Locale.ROOT));
        String type = extension == null ? null : CONTENT_TYPES.get(extension);
        if (type == null) {
            throw new GeneralException(ErrorStatus.UNSUPPORTED_MEDIA_TYPE);
        }
        if (file.getSize() > (type.startsWith("image/") ? 5 : 10) * MB) {
            throw new GeneralException(ErrorStatus.CONTENT_TOO_LARGE);
        }
        String key = "projects/%d/criteria/%d/%s.%s".formatted(
                version.getProject().getId(), version.getId(), UUID.randomUUID(), extension);
        return CriteriaFile.builder()
                .criteriaVersion(version)
                .storageKey(key)
                .originalFilename(filename)
                .mimeType(type)
                .fileSizeBytes(file.getSize())
                .build();
    }

    private void deleteAfterRollback(String key) {
        try {
            s3.deleteObject(DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build());
        } catch (RuntimeException e) {
            log.error("Failed to delete S3 object after rollback: bucket={}, key={}", bucket, key, e);
        }
    }
}
