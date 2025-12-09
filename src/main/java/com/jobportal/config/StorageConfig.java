package com.jobportal.config;

import com.jobportal.service.AzureStorageService;
import com.jobportal.service.GoogleCloudStorageService;
import com.jobportal.service.StorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Configuration
public class StorageConfig {
    private static final Logger logger = LoggerFactory.getLogger(StorageConfig.class);

    @Bean
    @Primary
    @ConditionalOnProperty(name = "storage.provider", havingValue = "azure", matchIfMissing = true)
    public StorageService azureStorageService(
            @Value("${azure.storage.connection-string}") String connectionString,
            @Value("${azure.storage.container-name}") String containerName) {
        logger.info("Using Azure Blob Storage as the storage provider");
        return new AzureStorageService(connectionString, containerName);
    }

    @Bean
    @Primary
    @ConditionalOnProperty(name = "storage.provider", havingValue = "gcs")
    public StorageService googleCloudStorageService(
            @Value("${gcs.project-id:}") String projectId,
            @Value("${gcs.bucket-name:}") String bucketName,
            @Value("${gcs.service-account-key-path:}") String serviceAccountKeyPath,
            @Value("${gcs.use-application-default-credentials:false}") boolean useApplicationDefaultCredentials) {
        logger.info("Using Google Cloud Storage as the storage provider");
        return new GoogleCloudStorageService(projectId, bucketName, serviceAccountKeyPath, useApplicationDefaultCredentials);
    }
}

