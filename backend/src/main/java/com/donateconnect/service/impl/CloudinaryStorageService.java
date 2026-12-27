package com.donateconnect.service.impl;

import com.donateconnect.service.StorageService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Cloudinary-backed implementation of StorageService using Java's built-in HttpClient.
 * Performs signed image uploads via Cloudinary's REST API with zero extra SDK dependencies.
 */
@Slf4j
public class CloudinaryStorageService implements StorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif", "webp"
    );

    private static final Map<String, String> CONTENT_TYPE_MAP = Map.of(
            "jpg",  "image/jpeg",
            "jpeg", "image/jpeg",
            "png",  "image/png",
            "gif",  "image/gif",
            "webp", "image/webp"
    );

    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final String folder;
    private final StorageService localFallback;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public CloudinaryStorageService(
            String cloudName,
            String apiKey,
            String apiSecret,
            String folder,
            StorageService localFallback
    ) {
        this.cloudName = cloudName.trim();
        this.apiKey = apiKey.trim();
        this.apiSecret = apiSecret.trim();
        this.folder = (folder == null || folder.isBlank()) ? "donateconnect" : folder.trim();
        this.localFallback = localFallback;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
        this.objectMapper = new ObjectMapper();
        log.info("Cloudinary storage enabled (cloud={}, folder={})", this.cloudName, this.folder);
    }

    @Override
    public String store(byte[] data, String originalFilename) throws IOException {
        String extension = getExtension(originalFilename);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException(
                    "File type not allowed: " + extension + ". Only image files (jpg, jpeg, png, gif, webp) are permitted.");
        }

        String safeFilename = UUID.randomUUID() + "." + extension;
        String contentType = CONTENT_TYPE_MAP.getOrDefault(extension, "application/octet-stream");
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String signature = generateSignature(folder, timestamp, apiSecret);

        String boundary = "----DonateConnectBoundary" + UUID.randomUUID().toString().replace("-", "");
        byte[] body = buildMultipartBody(boundary, data, safeFilename, contentType, apiKey, timestamp, folder, signature);

        URI uploadUri = URI.create("https://api.cloudinary.com/v1_1/" + cloudName + "/image/upload");
        HttpRequest request = HttpRequest.newBuilder(uploadUri)
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.error("Cloudinary upload failed (HTTP {}): {}", response.statusCode(), response.body());
                throw new IOException("Cloudinary upload failed with HTTP " + response.statusCode());
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode secureUrl = root.get("secure_url");
            if (secureUrl == null || secureUrl.asText().isBlank()) {
                throw new IOException("Cloudinary response missing secure_url");
            }

            String url = secureUrl.asText();
            log.info("Uploaded image to Cloudinary: {}", url);
            return url;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Cloudinary upload interrupted", e);
        }
    }

    @Override
    public byte[] load(String filename) throws IOException {
        // Legacy relative paths (/api/donations/photo/{filename}) fall back to local storage if present.
        if (localFallback != null) {
            return localFallback.load(filename);
        }
        throw new IOException("File not found: " + filename);
    }

    @Override
    public void delete(String filename) {
        if (localFallback != null) {
            localFallback.delete(filename);
        }
    }

    @Override
    public String getContentType(String filename) {
        String ext = getExtension(filename);
        return CONTENT_TYPE_MAP.getOrDefault(ext, "application/octet-stream");
    }

    /**
     * Cloudinary requires signed params sorted alphabetically as "k1=v1&k2=v2<apiSecret>" hashed with SHA-1.
     */
    static String generateSignature(String folder, String timestamp, String apiSecret) {
        String payload = "folder=" + folder + "&timestamp=" + timestamp + apiSecret;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 algorithm unavailable", e);
        }
    }

    private byte[] buildMultipartBody(
            String boundary,
            byte[] fileData,
            String filename,
            String contentType,
            String apiKey,
            String timestamp,
            String folder,
            String signature
    ) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeTextField(out, boundary, "api_key", apiKey);
        writeTextField(out, boundary, "timestamp", timestamp);
        writeTextField(out, boundary, "folder", folder);
        writeTextField(out, boundary, "signature", signature);

        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Type: " + contentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(fileData);
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
        out.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }

    private void writeTextField(ByteArrayOutputStream out, String boundary, String name, String value) throws IOException {
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(value.getBytes(StandardCharsets.UTF_8));
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase();
    }
}
