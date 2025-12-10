package com.jobportal.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;

/**
 * Interface for storage service implementations.
 * Provides abstraction for different cloud storage providers (Azure Blob Storage, Google Cloud Storage, etc.)
 */
public interface StorageService {
    /**
     * Upload a file and return the full public URL
     * 
     * @param file The file to upload
     * @param folder The folder/path prefix where the file should be stored
     * @return The full public URL of the uploaded file
     * @throws Exception If upload fails
     */
    String uploadFile(MultipartFile file, String folder) throws Exception;

    /**
     * Upload a file and return only the storage path (not the full URL)
     * 
     * @param file The file to upload
     * @param folder The folder/path prefix where the file should be stored
     * @return The storage path of the uploaded file (e.g., "folder/filename.ext" or "gs://bucket/folder/filename.ext")
     * @throws Exception If upload fails
     */
    String uploadFileAndReturnPath(MultipartFile file, String folder) throws Exception;

    /**
     * Get an InputStream for reading a file from storage
     * 
     * @param filePath The path to the file in storage
     * @return InputStream for reading the file
     * @throws Exception If file retrieval fails
     */
    InputStream getFileStream(String filePath) throws Exception;

    /**
     * Get the content type (MIME type) of a file in storage
     * 
     * @param filePath The path to the file in storage
     * @return The content type of the file (e.g., "image/jpeg", "application/pdf")
     * @throws Exception If file retrieval fails
     */
    String getFileContentType(String filePath) throws Exception;
}




