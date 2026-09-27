package com.recruitai.access.controller;

import com.recruitai.access.service.CvAccessService;
import com.recruitai.common.security.AuthenticatedUser;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cvs")
@Validated
public class CvAccessController {
    private final CvAccessService access;
    public CvAccessController(CvAccessService access) { this.access = access; }

    @GetMapping("/{id}/download")
    public ResponseEntity<org.springframework.core.io.Resource> download(@PathVariable UUID id,
            @RequestParam(required = false) UUID applicationId,
            @RequestParam(required = false) @Size(min = 1, max = 500) String purpose,
            @AuthenticationPrincipal AuthenticatedUser user) {
        var result = access.download(id, user.userId(), user.role(), applicationId, purpose);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(result.originalFilename(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(result.mimeType()))
                .contentLength(result.sizeBytes()).body(result.resource());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<DeletionResponse> delete(@PathVariable UUID id,
            @RequestParam @PositiveOrZero long version,
            @AuthenticationPrincipal AuthenticatedUser user) {
        var result = access.delete(id, user.userId(), user.role(), version);
        return ResponseEntity.accepted().location(URI.create("/api/v1/cvs/" + id))
                .cacheControl(CacheControl.noStore())
                .body(new DeletionResponse(result.id(), result.deletionState()));
    }

    public record DeletionResponse(UUID id, String deletionState) {}
}
