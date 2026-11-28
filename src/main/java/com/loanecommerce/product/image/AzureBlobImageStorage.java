package com.loanecommerce.product.image;

import java.io.ByteArrayInputStream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.azure.storage.blob.BlobClient;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.loanecommerce.common.config.AppProperties;
import com.loanecommerce.common.exception.ApiException;

/**
 * Azure Blob Storage. The container must allow anonymous blob read (public access level "Blob") so the Next.js
 * site can load the images by URL. Connection string and container name come from environment variables.
 */
@Component
public class AzureBlobImageStorage implements ImageStorage {

    private final AppProperties.Storage cfg;
    private volatile BlobContainerClient container;

    public AzureBlobImageStorage(AppProperties props) {
        this.cfg = props.storage();
    }

    @Override
    public String store(String blobName, byte[] data, String contentType) {
        BlobClient blob = container().getBlobClient(blobName);
        blob.upload(new ByteArrayInputStream(data), data.length, true);
        blob.setHttpHeaders(new BlobHttpHeaders()
                .setContentType(contentType)
                .setCacheControl("public, max-age=31536000, immutable"));
        return blob.getBlobUrl();
    }

    private BlobContainerClient container() {
        if (container == null) {
            synchronized (this) {
                if (container == null) {
                    if (cfg.blobConnectionString() == null || cfg.blobConnectionString().isBlank()) {
                        throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_NOT_CONFIGURED",
                                "Image storage is not configured");
                    }
                    BlobContainerClient c = new BlobServiceClientBuilder()
                            .connectionString(cfg.blobConnectionString())
                            .buildClient()
                            .getBlobContainerClient(cfg.container());
                    c.createIfNotExists();
                    container = c;
                }
            }
        }
        return container;
    }
}
