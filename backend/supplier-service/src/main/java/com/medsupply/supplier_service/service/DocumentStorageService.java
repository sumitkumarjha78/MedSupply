package com.medsupply.supplier_service.service;

import com.medsupply.supplier_service.exception.DocumentValidationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;

@Service
public class DocumentStorageService {

    public static final String PDF = "application/pdf";
    public static final String PNG = "image/png";
    public static final String JPEG = "image/jpeg";

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(PDF, PNG, JPEG);
    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };
    private static final byte[] JPEG_SIGNATURE = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF
    };
    private static final byte[] PDF_SIGNATURE = {'%', 'P', 'D', 'F'};

    private final Path storageRoot;
    private final long maxBytes;

    public DocumentStorageService(
            @Value("${document.storage.directory}") String directory,
            @Value("${document.storage.max-bytes}") long maxBytes) {
        this.storageRoot = Paths.get(directory).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
        try {
            Files.createDirectories(storageRoot);
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Unable to initialize supplier document storage directory", ex);
        }
    }

    public StoredDocument store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new DocumentValidationException("Document file is required");
        }
        if (file.getSize() > maxBytes) {
            throw DocumentValidationException.payloadTooLarge(
                    "Document exceeds the maximum allowed size of " + maxBytes + " bytes");
        }

        String contentType = normalizeContentType(file.getContentType());
        if (!ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new DocumentValidationException(
                    "Unsupported document type. Only PDF, PNG and JPEG files are accepted");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new DocumentValidationException("Unable to read the uploaded document");
        }
        if (bytes.length == 0) {
            throw new DocumentValidationException("Document file is empty");
        }
        if (!matchesSignature(bytes, contentType)) {
            throw new DocumentValidationException(
                    "File contents do not match the declared document type");
        }

        String storageKey = UUID.randomUUID() + extensionFor(contentType);
        Path target = resolveStorageKey(storageKey);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to persist supplier document", ex);
        }

        return new StoredDocument(storageKey, contentType, bytes.length, sha256(bytes));
    }

    public byte[] read(String storageKey, String expectedSha256) {
        Path path = resolveStorageKey(storageKey);
        try {
            byte[] bytes = Files.readAllBytes(path);
            String checksum = sha256(bytes);
            if (expectedSha256 != null && !expectedSha256.isBlank()
                    && !checksum.equalsIgnoreCase(expectedSha256)) {
                throw new DocumentValidationException(
                        "Stored document failed integrity verification");
            }
            return bytes;
        } catch (IOException ex) {
            throw new com.medsupply.supplier_service.exception.ResourceNotFoundException(
                    "Stored document could not be found");
        }
    }

    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolveStorageKey(storageKey));
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to delete stored supplier document", ex);
        }
    }

    Path resolveStorageKey(String storageKey) {
        if (storageKey == null || storageKey.isBlank()
                || storageKey.contains("/") || storageKey.contains("\\")
                || storageKey.contains("..")) {
            throw new DocumentValidationException("Invalid document storage key");
        }
        Path resolved = storageRoot.resolve(storageKey).normalize();
        if (!resolved.startsWith(storageRoot)) {
            throw new DocumentValidationException("Invalid document storage key");
        }
        return resolved;
    }

    private String normalizeContentType(String contentType) {
        if (contentType == null) {
            return "";
        }
        String normalized = contentType.split(";")[0].trim().toLowerCase();
        if ("image/jpg".equals(normalized)) {
            return JPEG;
        }
        return normalized;
    }

    private boolean matchesSignature(byte[] bytes, String contentType) {
        return switch (contentType) {
            case PDF -> startsWith(bytes, PDF_SIGNATURE);
            case PNG -> startsWith(bytes, PNG_SIGNATURE);
            case JPEG -> startsWith(bytes, JPEG_SIGNATURE);
            default -> false;
        };
    }

    private boolean startsWith(byte[] bytes, byte[] signature) {
        if (bytes.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (bytes[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }

    private String extensionFor(String contentType) {
        return switch (contentType) {
            case PDF -> ".pdf";
            case PNG -> ".png";
            case JPEG -> ".jpg";
            default -> throw new DocumentValidationException("Unsupported document type");
        };
    }

    private String sha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    public record StoredDocument(
            String storageKey,
            String contentType,
            long byteSize,
            String sha256
    ) {}
}
