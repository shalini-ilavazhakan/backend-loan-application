package com.loanecommerce.product.image;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.loanecommerce.common.security.SecurityUtils;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/admin/images")
@Tag(name = "Images (admin)")
public class ImageUploadController {

    private final ImageUploadService uploads;

    public ImageUploadController(ImageUploadService uploads) {
        this.uploads = uploads;
    }

    /** multipart/form-data with a "file" part. Returns {"url": "..."} to put in a product's images list. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('PRODUCT_MANAGE')")
    public ResponseEntity<Map<String, String>> upload(@RequestPart("file") MultipartFile file) {
        String url = uploads.upload(file, SecurityUtils.currentUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("url", url));
    }
}
