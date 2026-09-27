package com.recruitai.cv.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.cv.config.CvProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class LocalCvFileStorage implements CvFileStorage {
    private static final Set<PosixFilePermission> OWNER_ONLY = Set.of(
            PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
    private final Path root;

    public LocalCvFileStorage(CvProperties properties) {
        try {
            Path configured = properties.getStorageRoot().toAbsolutePath().normalize();
            Files.createDirectories(configured);
            if (Files.isSymbolicLink(configured)) throw new IOException("CV storage root cannot be a symbolic link");
            this.root = configured.toRealPath(LinkOption.NOFOLLOW_LINKS);
            try { Files.setPosixFilePermissions(root, Set.of(PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE)); }
            catch (UnsupportedOperationException ignored) { /* Windows ACLs apply. */ }
        } catch (IOException exception) {
            throw new IllegalStateException("CV storage could not be initialized", exception);
        }
    }

    @Override
    public StoredFile store(String extension, byte[] content) {
        String storedFilename = UUID.randomUUID() + "." + extension;
        Path target = resolve(storedFilename);
        try {
            Files.write(target, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            try { Files.setPosixFilePermissions(target, OWNER_ONLY); }
            catch (UnsupportedOperationException ignored) { /* Windows ACLs are inherited from the private root. */ }
            return new StoredFile(storedFilename, storedFilename);
        } catch (IOException exception) {
            throw unavailable();
        }
    }

    @Override
    public Resource load(String storageKey) {
        Path target = resolve(storageKey);
        if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) throw unavailable();
        return new FileSystemResource(target);
    }

    @Override
    public void delete(String storageKey) {
        try { Files.deleteIfExists(resolve(storageKey)); }
        catch (IOException exception) { throw unavailable(); }
    }

    private Path resolve(String storageKey) {
        if (storageKey == null || storageKey.isBlank() || storageKey.contains("/") || storageKey.contains("\\")
                || storageKey.contains("..")) throw unavailable();
        Path resolved = root.resolve(storageKey).normalize();
        if (!resolved.getParent().equals(root)) throw unavailable();
        return resolved;
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE",
                "CV storage is temporarily unavailable.");
    }
}
