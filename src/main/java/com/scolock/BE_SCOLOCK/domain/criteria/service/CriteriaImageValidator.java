package com.scolock.BE_SCOLOCK.domain.criteria.service;

import com.scolock.BE_SCOLOCK.global.apiPayload.code.status.ErrorStatus;
import com.scolock.BE_SCOLOCK.global.exception.GeneralException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Iterator;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

final class CriteriaImageValidator {

    // Bound the raster allocation before asking ImageIO to decode the full image.
    private static final long MAX_PIXELS = 24_000_000;

    private CriteriaImageValidator() {}

    static void validate(byte[] bytes, String mimeType) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
            }
            ImageReader reader = readers.next();
            try {
                boolean png = mimeType.equals("image/png");
                if (!reader.getFormatName().equalsIgnoreCase(png ? "png" : "jpeg")) {
                    throw new GeneralException(ErrorStatus.UNSUPPORTED_FILE);
                }
                if (png) {
                    validatePngChunks(bytes);
                } else if (bytes.length < 2 || bytes[bytes.length - 2] != (byte) 0xff
                        || bytes[bytes.length - 1] != (byte) 0xd9) {
                    throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
                }
                reader.setInput(input);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new GeneralException(ErrorStatus.CONTENT_TOO_LARGE);
                }
                reader.addIIOReadWarningListener((source, warning) -> {
                    throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
                });
                reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    // ImageIO can decode pixels without checking chunk checksums or reaching IEND.
    private static void validatePngChunks(byte[] bytes) {
        ByteBuffer chunks = ByteBuffer.wrap(bytes);
        chunks.position(8); // PNG signature already recognized by the reader
        while (chunks.remaining() >= 12) {
            int length = chunks.getInt();
            if (length < 0 || length > chunks.remaining() - 8) {
                break;
            }
            CRC32 crc = new CRC32();
            crc.update(bytes, chunks.position(), 4 + length);
            int type = chunks.getInt();
            chunks.position(chunks.position() + length);
            if ((int) crc.getValue() != chunks.getInt()) {
                break;
            }
            if (type == 0x49454e44 && length == 0 && !chunks.hasRemaining()) { // IEND
                return;
            }
        }
        throw new GeneralException(ErrorStatus.FILE_PARSE_FAILED);
    }
}
