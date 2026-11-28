package com.loanecommerce.product.image;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.common.exception.BadRequestException;

@Service
public class ImageUploadService {

    private final ImageValidator validator;
    private final ImageStorage storage;
    private final AuditService audit;
    private final Clock clock;

    public ImageUploadService(ImageValidator validator, ImageStorage storage, AuditService audit, Clock clock) {
        this.validator = validator;
        this.storage = storage;
        this.audit = audit;
        this.clock = clock;
    }

    /** Validates then uploads under a random name; the client-supplied filename is never used. */
    public String upload(MultipartFile file, String actorId) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("INVALID_IMAGE", "No image file was uploaded");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("INVALID_IMAGE", "The uploaded file could not be read");
        }
        ImageValidator.ValidImage image = validator.validate(data);
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        String blobName = "products/%d/%02d/%s.%s".formatted(today.getYear(), today.getMonthValue(),
                UUID.randomUUID(), image.extension());
        String url = storage.store(blobName, data, image.contentType());
        audit.log(actorId, "IMAGE_UPLOADED", "image", blobName, Map.of("bytes", data.length));
        return url;
    }
}
