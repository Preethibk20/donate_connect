package com.donateconnect.service;

import com.donateconnect.service.impl.CloudinaryStorageService;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class CloudinaryStorageServiceTest {

    @Test
    void store_InvalidExtension_ShouldThrowIllegalArgumentException() {
        CloudinaryStorageService service = new CloudinaryStorageService(
                "demo-cloud", "12345", "secret", "donateconnect", null);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> service.store("hello".getBytes(StandardCharsets.UTF_8), "malware.exe")
        );
        assertTrue(ex.getMessage().contains("File type not allowed"));
    }

    @Test
    void getContentType_KnownExtensions_ShouldReturnCorrectMime() {
        CloudinaryStorageService service = new CloudinaryStorageService(
                "demo-cloud", "12345", "secret", "donateconnect", null);

        assertEquals("image/jpeg", service.getContentType("photo.jpg"));
        assertEquals("image/jpeg", service.getContentType("photo.JPEG"));
        assertEquals("image/png", service.getContentType("photo.png"));
        assertEquals("image/webp", service.getContentType("photo.webp"));
        assertEquals("application/octet-stream", service.getContentType("photo.unknown"));
    }

    @Test
    void generateSignature_MatchesCloudinarySha1Spec() throws Exception {
        String folder = "donateconnect";
        String timestamp = "1700000000";
        String secret = "myApiSecret";

        // Invoke package-accessible helper via reflection since it's package-private in service.impl
        var method = CloudinaryStorageService.class.getDeclaredMethod(
                "generateSignature", String.class, String.class, String.class);
        method.setAccessible(true);
        String actual = (String) method.invoke(null, folder, timestamp, secret);

        String expectedPayload = "folder=donateconnect&timestamp=1700000000myApiSecret";
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        String expected = HexFormat.of().formatHex(md.digest(expectedPayload.getBytes(StandardCharsets.UTF_8)));

        assertEquals(expected, actual);
        assertEquals(40, actual.length());
    }
}
