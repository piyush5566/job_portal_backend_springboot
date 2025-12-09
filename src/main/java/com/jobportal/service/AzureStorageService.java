package com.jobportal.service;

import com.azure.storage.blob.*;
import com.azure.storage.blob.models.BlobProperties;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.UUID;

public class AzureStorageService implements StorageService {
    private String connectionString;
    private String containerName;

    public AzureStorageService() {
        // Default constructor for Spring
    }

    public AzureStorageService(String connectionString, String containerName) {
        this.connectionString = connectionString;
        this.containerName = containerName;
    }

    @Override
    public String uploadFile(MultipartFile file, String folder) throws Exception {
        BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();
        BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
        String original = file.getOriginalFilename();
        String safeOriginal = (original != null ? original : "file")
                .replaceAll("[^a-zA-Z0-9._()\\- ]", "_");
        String filename = folder + "/" + UUID.randomUUID() + "_" + safeOriginal;
        BlobClient blobClient = containerClient.getBlobClient(filename);
        try (InputStream is = file.getInputStream()) {
            blobClient.upload(is, file.getSize(), true);
        }
        return blobClient.getBlobUrl();
    }

    @Override
    public InputStream getFileStream(String filePath) throws Exception {
        BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();
        BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
        BlobClient blobClient = containerClient.getBlobClient(filePath);
        return blobClient.openInputStream();
    }

    @Override
    public String uploadFileAndReturnPath(MultipartFile file, String folder) throws Exception {
        BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();
        BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
        String filename = folder + "/" + UUID.randomUUID() + "_" + file.getOriginalFilename();
        BlobClient blobClient = containerClient.getBlobClient(filename);
        try (InputStream is = file.getInputStream()) {
            blobClient.upload(is, file.getSize(), true);
        }
        return filename; // Only the blob path, not the public URL
    }

    @Override
    public String getFileContentType(String filePath) throws Exception {
        BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();
        BlobContainerClient containerClient = blobServiceClient.getBlobContainerClient(containerName);
        BlobClient blobClient = containerClient.getBlobClient(filePath);
        BlobProperties properties = blobClient.getProperties();
        return properties.getContentType();
    }

    public String getConnectionString() {
        return connectionString;
    }

    public String getContainerName() {
        return containerName;
    }
}

