package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaFile;
import com.scolock.BE_SCOLOCK.domain.criteria.entity.CriteriaVersion;
import com.scolock.BE_SCOLOCK.domain.criteria.enums.ExtractionStatus;
import com.scolock.BE_SCOLOCK.domain.criteria.repository.CriteriaFileRepository;
import com.scolock.BE_SCOLOCK.domain.criteria.service.CriteriaFileValidator.ValidatedFile;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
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
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Slf4j
@Service
public class CriteriaFileService {

    private final CriteriaFileRepository criteriaFileRepository;
    private final S3Client s3;
    private final String bucket;

    public CriteriaFileService(CriteriaFileRepository repository, @Lazy S3Client s3,
                               @Value("${app.s3.bucket}") String bucket) {
        this.criteriaFileRepository = repository;
        this.s3 = s3;
        this.bucket = bucket;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void store(CriteriaVersion version, List<ValidatedFile> files) {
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
        List<CriteriaFile> attachments = new ArrayList<>();
        for (ValidatedFile file : files) {
            CriteriaFile attachment = metadata(version, file);
            attachments.add(attachment);
            String key = attachment.getStorageKey();
            try (InputStream stream = file.upload().getInputStream()) {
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
        criteriaFileRepository.saveAll(attachments);
    }

    public byte[] readImage(String storageKey) {
        return s3.getObjectAsBytes(request -> request.bucket(bucket).key(storageKey)).asByteArray();
    }

    private CriteriaFile metadata(CriteriaVersion version, ValidatedFile file) {
        String key = "projects/%d/criteria/%d/%s.%s".formatted(
                version.getProject().getId(), version.getId(), UUID.randomUUID(), file.extension());
        return CriteriaFile.builder()
                .criteriaVersion(version)
                .storageKey(key)
                .originalFilename(file.filename())
                .mimeType(file.mimeType())
                .extractedText(file.extractedText())
                .textExtractionStatus(file.extractedText() == null
                        ? ExtractionStatus.NOT_APPLICABLE : ExtractionStatus.COMPLETED)
                .fileSizeBytes(file.upload().getSize())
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
