package com.showpass.service.impl;

import com.showpass.service.QrCodeService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class QrCodeServiceImplTest {

    @InjectMocks
    private QrCodeServiceImpl qrCodeService;

    @Test
    void generateQrCode_shouldReturnValidPngImage() throws Exception {

        String content = "SHOWPASS-TEST-QR-TOKEN";

        byte[] qrImage = qrCodeService.generateQrCode(
                content,
                300,
                300
        );

        assertNotNull(qrImage);
        assertTrue(qrImage.length > 0);

        BufferedImage image = ImageIO.read(
                new ByteArrayInputStream(qrImage)
        );

        assertNotNull(image);
        assertEquals(300, image.getWidth());
        assertEquals(300, image.getHeight());
    }

    @Test
    void generateQrCode_shouldRejectEmptyContent() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> qrCodeService.generateQrCode(
                        " ",
                        300,
                        300
                )
        );

        assertEquals(
                "QR code content cannot be empty",
                exception.getMessage()
        );
    }

    @Test
    void generateQrCode_shouldRejectInvalidDimensions() {

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> qrCodeService.generateQrCode(
                        "SHOWPASS-TEST-TOKEN",
                        0,
                        300
                )
        );

        assertEquals(
                "QR code dimensions must be positive",
                exception.getMessage()
        );
    }
}