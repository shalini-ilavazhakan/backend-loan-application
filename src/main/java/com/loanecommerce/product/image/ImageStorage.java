package com.loanecommerce.product.image;

public interface ImageStorage {

    /** Stores the bytes and returns the public URL. */
    String store(String blobName, byte[] data, String contentType);
}
