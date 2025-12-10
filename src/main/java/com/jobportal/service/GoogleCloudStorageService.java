package com.jobportal.service;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.ReadChannel;
import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class GoogleCloudStorageService implements StorageService {
    private static final Logger logger = LoggerFactory.getLogger(GoogleCloudStorageService.class);

    private String projectId;
    private String bucketName;
    private String serviceAccountKeyPath;
    private boolean useApplicationDefaultCredentials;

    public GoogleCloudStorageService() {
        // Default constructor for Spring
    }

    public GoogleCloudStorageService(String projectId, String bucketName, String serviceAccountKeyPath, boolean useApplicationDefaultCredentials) {
        this.projectId = projectId;
        this.bucketName = bucketName;
        this.serviceAccountKeyPath = serviceAccountKeyPath;
        this.useApplicationDefaultCredentials = useApplicationDefaultCredentials;
    }

    private volatile Storage storage;

    /**
     * Initialize Google Cloud Storage client based on configuration
     */
    private Storage getStorage() throws Exception {
        // First check (fast path) - no synchronization needed if already initialized
        if (storage != null) {
            return storage;
        }

        // Synchronize only when initialization is needed
        synchronized (this) {
            // Second check - ensure only one thread creates the instance
            if (storage != null) {
                return storage;
            }

            StorageOptions.Builder builder = StorageOptions.newBuilder();

            if (useApplicationDefaultCredentials) {
                // Use Application Default Credentials (for GCP environments)
                logger.info("Using Application Default Credentials for GCS authentication");
                builder.setProjectId(projectId);
                storage = builder.build().getService();
            } else if (serviceAccountKeyPath != null && !serviceAccountKeyPath.trim().isEmpty()) {
                // Use Service Account JSON key file
                logger.info("Using Service Account key file for GCS authentication: {}", serviceAccountKeyPath);
                GoogleCredentials credentials;
                try (FileInputStream serviceAccountStream = new FileInputStream(serviceAccountKeyPath)) {
                    credentials = GoogleCredentials.fromStream(serviceAccountStream);
                }
                builder.setProjectId(projectId)
                       .setCredentials(credentials);
                storage = builder.build().getService();
            } else {
                // Try to use environment variable for service account JSON
                String serviceAccountJson = System.getenv("GCS_SERVICE_ACCOUNT_JSON");
                if (serviceAccountJson != null && !serviceAccountJson.trim().isEmpty()) {
                    logger.info("Using Service Account JSON from environment variable for GCS authentication");
                    GoogleCredentials credentials = GoogleCredentials.fromStream(
                        new java.io.ByteArrayInputStream(serviceAccountJson.getBytes(StandardCharsets.UTF_8))
                    );
                    builder.setProjectId(projectId)
                           .setCredentials(credentials);
                    storage = builder.build().getService();
                } else {
                    // Fall back to Application Default Credentials
                    logger.info("No explicit credentials found, using Application Default Credentials for GCS");
                    builder.setProjectId(projectId);
                    storage = builder.build().getService();
                }
            }

            return storage;
        }
    }

    @Override
    public String uploadFile(MultipartFile file, String folder) throws Exception {
        String filePath = uploadFileAndReturnPath(file, folder);
        // Return public URL
        return String.format("https://storage.googleapis.com/%s/%s", bucketName, filePath);
    }

    @Override
    public String uploadFileAndReturnPath(MultipartFile file, String folder) throws Exception {
        if (bucketName == null || bucketName.trim().isEmpty()) {
            throw new IllegalStateException("GCS bucket name is not configured");
        }

        Storage storageClient = getStorage();
        String original = file.getOriginalFilename();
        String safeOriginal = (original != null ? original : "file")
                .replaceAll("[^a-zA-Z0-9._()\\- ]", "_");
        String filename = folder + "/" + UUID.randomUUID() + "_" + safeOriginal;
        BlobId blobId = BlobId.of(bucketName, filename);
        BlobInfo blobInfo = BlobInfo.newBuilder(blobId)
                .setContentType(file.getContentType())
                .build();

        try (InputStream is = file.getInputStream()) {
            storageClient.createFrom(blobInfo, is);
        }

        return filename;
    }

    @Override
    public InputStream getFileStream(String filePath) throws Exception {
        if (bucketName == null || bucketName.trim().isEmpty()) {
            throw new IllegalStateException("GCS bucket name is not configured");
        }

        Storage storageClient = getStorage();
        BlobId blobId = BlobId.of(bucketName, filePath);
        Blob blob = storageClient.get(blobId);
        
        if (blob == null) {
            throw new Exception("File not found: " + filePath);
        }

        ReadChannel readChannel = blob.reader();
        return Channels.newInputStream(readChannel);
    }

    @Override
    public String getFileContentType(String filePath) throws Exception {
        if (bucketName == null || bucketName.trim().isEmpty()) {
            throw new IllegalStateException("GCS bucket name is not configured");
        }

        Storage storageClient = getStorage();
        BlobId blobId = BlobId.of(bucketName, filePath);
        Blob blob = storageClient.get(blobId);
        
        if (blob == null) {
            throw new Exception("File not found: " + filePath);
        }

        String contentType = blob.getContentType();
        return contentType != null ? contentType : "application/octet-stream";
    }
}

