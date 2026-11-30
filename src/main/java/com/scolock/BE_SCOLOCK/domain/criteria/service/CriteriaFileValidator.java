package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Component
public class CriteriaFileValidator {

    private static final long MB = 1024L * 1024;
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "txt", "text/plain", "md", "text/markdown", "pdf", "application/pdf",
            "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png");

    public List<ValidatedFile> validate(List<MultipartFile> files) {
        if (files == null) {
            return List.of();
        }
        if (files.size() > 10) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
        if (files.stream().mapToLong(MultipartFile::getSize).sum() > 30 * MB) {
            throw new GeneralException(ErrorStatus.CONTENT_TOO_LARGE);
        }

        return files.stream().map(this::validateFile).toList();
    }

    private ValidatedFile validateFile(MultipartFile file) {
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
        return new ValidatedFile(file, filename, extension, type);
    }

    public record ValidatedFile(
            MultipartFile upload,
            String filename,
            String extension,
            String mimeType
    ) {
    }
}
