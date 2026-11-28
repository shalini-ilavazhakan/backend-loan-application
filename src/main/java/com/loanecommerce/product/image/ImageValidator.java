package com.loanecommerce.product.image;

import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.AppProperties;
import com.loanecommerce.common.exception.BadRequestException;

/**
 * Accepts only JPEG, PNG and WebP up to the configured size (5 MB). The type is decided from the file's
 * leading bytes, never from the client-supplied filename or Content-Type, which can be spoofed.
 */
@Component
public class ImageValidator {

    public record ValidImage(String contentType, String extension) {
    }

    private final long maxBytes;

    public ImageValidator(AppProperties props) {
        this.maxBytes = props.storage().maxFileSizeBytes();
    }

    public ValidImage validate(byte[] data) {
        if (data == null || data.length == 0) {
            throw new BadRequestException("INVALID_IMAGE", "The uploaded file is empty");
        }
        if (data.length > maxBytes) {
            throw new BadRequestException("IMAGE_TOO_LARGE", "Image must be 5 MB or smaller");
        }
        if (startsWith(data, 0xFF, 0xD8, 0xFF)) {
            return new ValidImage("image/jpeg", "jpg");
        }
        if (startsWith(data, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {
            return new ValidImage("image/png", "png");
        }
        if (data.length >= 12 && startsWith(data, 'R', 'I', 'F', 'F') && data[8] == 'W' && data[9] == 'E'
                && data[10] == 'B' && data[11] == 'P') {
            return new ValidImage("image/webp", "webp");
        }
        throw new BadRequestException("INVALID_IMAGE_TYPE", "Only JPEG, PNG and WebP images are allowed");
    }

    private static boolean startsWith(byte[] data, int... signature) {
        if (data.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((data[i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }
}
