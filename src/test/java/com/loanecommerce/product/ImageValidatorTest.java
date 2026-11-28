package com.loanecommerce.product;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.product.image.ImageValidator;
import com.loanecommerce.testsupport.TestProps;

class ImageValidatorTest {

    private final ImageValidator validator = new ImageValidator(TestProps.defaults());

    private static byte[] bytes(int... values) {
        byte[] b = new byte[Math.max(values.length, 16)];
        for (int i = 0; i < values.length; i++) {
            b[i] = (byte) values[i];
        }
        return b;
    }

    @Test
    void acceptsJpeg() {
        assertEquals("image/jpeg", validator.validate(bytes(0xFF, 0xD8, 0xFF, 0xE0)).contentType());
    }

    @Test
    void acceptsPng() {
        var img = validator.validate(bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A));
        assertEquals("image/png", img.contentType());
        assertEquals("png", img.extension());
    }

    @Test
    void acceptsWebp() {
        byte[] webp = bytes('R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P');
        assertEquals("image/webp", validator.validate(webp).contentType());
    }

    @Test
    void rejectsGif_pdf_andScripts_evenIfNamedLikeImages() {
        assertThrows(BadRequestException.class, () -> validator.validate(bytes('G', 'I', 'F', '8', '9', 'a')));
        assertThrows(BadRequestException.class, () -> validator.validate(bytes('%', 'P', 'D', 'F', '-')));
        assertThrows(BadRequestException.class, () -> validator.validate("<script>alert(1)</script>".getBytes()));
    }

    @Test
    void rejectsEmptyFile() {
        assertThrows(BadRequestException.class, () -> validator.validate(new byte[0]));
        assertThrows(BadRequestException.class, () -> validator.validate(null));
    }

    @Test
    void rejectsFilesOverFiveMegabytes_butAcceptsExactlyFive() {
        byte[] exactly = new byte[5 * 1024 * 1024];
        exactly[0] = (byte) 0xFF;
        exactly[1] = (byte) 0xD8;
        exactly[2] = (byte) 0xFF;
        assertEquals("image/jpeg", validator.validate(exactly).contentType());

        byte[] tooBig = new byte[5 * 1024 * 1024 + 1];
        tooBig[0] = (byte) 0xFF;
        tooBig[1] = (byte) 0xD8;
        tooBig[2] = (byte) 0xFF;
        BadRequestException ex = assertThrows(BadRequestException.class, () -> validator.validate(tooBig));
        assertEquals("IMAGE_TOO_LARGE", ex.getCode());
    }
}
