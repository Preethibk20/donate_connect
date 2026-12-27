package com.donateconnect.config;

import com.donateconnect.service.StorageService;
import com.donateconnect.service.impl.CloudinaryStorageService;
import com.donateconnect.service.impl.LocalStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class StorageConfig {

    @Bean
    public StorageService storageService(
            @Value("${app.storage.upload-dir:uploads/}") String uploadDir,
            @Value("${app.storage.cloudinary.cloud-name:}") String cloudName,
            @Value("${app.storage.cloudinary.api-key:}") String apiKey,
            @Value("${app.storage.cloudinary.api-secret:}") String apiSecret,
            @Value("${app.storage.cloudinary.folder:donateconnect}") String folder
    ) {
        LocalStorageService localStorage = new LocalStorageService(uploadDir);
        localStorage.init();

        boolean cloudinaryConfigured = !isBlank(cloudName) && !isBlank(apiKey) && !isBlank(apiSecret);
        if (cloudinaryConfigured) {
            return new CloudinaryStorageService(cloudName, apiKey, apiSecret, folder, localStorage);
        }

        log.info("Cloudinary credentials not configured; falling back to local filesystem storage.");
        return localStorage;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
