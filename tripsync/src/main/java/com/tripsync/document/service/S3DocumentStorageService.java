package com.tripsync.document.service;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.UUID;

@Slf4j
@Service
@Profile("s3")
public class S3DocumentStorageService implements DocumentStorage{

    private static final String PREFIX = "documents/";

    private final S3Client s3Client;
    private final String bucket;

    public S3DocumentStorageService(@Value("${app.aws.region}") String region,
                                    @Value("${app.aws.bucket}") String bucket) {
        this.bucket = bucket;
        // Credentials come from the AWS_ACCESS_KEY_ID and AWS_SECRET_ACCESS_KEY
        // environment variables through the SDK's default provider chain.
        this.s3Client = S3Client.builder().region(Region.of(region)).build();
    }

    @Override
    public String store(MultipartFile file) {
        String originalName = file.getOriginalFilename();
        String extension = "";
        if (originalName != null) {
            int dotIndex = originalName.lastIndexOf('.');
            if (dotIndex >= 0) {
                extension = originalName.substring(dotIndex).replaceAll("[^A-Za-z0-9]", "");
            }
        }
        String storageKey = UUID.randomUUID() + extension;
        try {
            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(PREFIX + storageKey)
                    .contentType(file.getContentType())
                    .build();
            s3Client.putObject(request,
                    RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
            return storageKey;
        } catch (IOException | SdkException exception) {
            log.error("S3 upload failed for bucket {}", bucket, exception);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to store the uploaded file");
        }
    }

    @Override
    public Resource load(String storageKey) {
        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(PREFIX + storageKey)
                    .build();
            return new InputStreamResource(s3Client.getObject(request));
        } catch (NoSuchKeyException exception) {
            log.error("S3 upload failed for bucket {}", bucket, exception);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Stored document file not found");
        } catch (SdkException exception) {
            log.error("S3 upload failed for bucket {}", bucket, exception);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to read the stored file");
        }
    }

    @Override
    public void delete(String storageKey) {
        try {
            s3Client.deleteObject(DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(PREFIX + storageKey)
                    .build());
        } catch (SdkException exception) {
            log.error("S3 upload failed for bucket {}", bucket, exception);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to delete the stored file");
        }
    }

    @PreDestroy
    public void close() {
        s3Client.close();
    }
}
