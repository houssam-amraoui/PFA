package com.recruitai.cv.controller;

import com.recruitai.common.exception.ApiException;
import com.recruitai.common.security.AuthenticatedUser;
import com.recruitai.cv.config.CvProperties;
import com.recruitai.cv.dto.CvDtos.*;
import com.recruitai.cv.service.CvDocumentService;
import com.recruitai.cv.service.CvAnalysisService;
import com.recruitai.cv.service.CvQueryParser;
import com.recruitai.cv.service.CvUploadService;
import com.recruitai.cv.service.CvUploadValidator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.Part;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/cvs")
@Validated
@PreAuthorize("hasRole('CANDIDATE')")
public class CvController {
    private final CvDocumentService documents;
    private final CvUploadService uploads;
    private final CvQueryParser queries;
    private final CvProperties properties;
    private final CvAnalysisService analyses;

    public CvController(CvDocumentService documents, CvUploadService uploads,
            CvQueryParser queries, CvProperties properties, CvAnalysisService analyses) {
        this.documents = documents; this.uploads = uploads; this.queries = queries;
        this.properties = properties; this.analyses = analyses;
    }

    @GetMapping("/upload-policy")
    public ResponseEntity<UploadPolicy> policy() {
        return privateOk(new UploadPolicy(properties.getMaxBytes(),
                List.of(CvUploadValidator.PDF, CvUploadValidator.DOCX), List.of(".pdf", ".docx")));
    }

    @GetMapping
    public ResponseEntity<PageResponse<CvView>> list(@RequestParam MultiValueMap<String, String> parameters,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(documents.list(user.userId(), user.role(), queries.parse(parameters)));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CvView> upload(@RequestPart("file") MultipartFile file,
            HttpServletRequest request, @AuthenticationPrincipal AuthenticatedUser user) {
        rejectUnexpectedParts(request);
        CvView result = uploads.upload(user.userId(), user.role(), file);
        return ResponseEntity.created(URI.create("/api/v1/cvs/" + result.id()))
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CvView> get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(documents.getOwned(id, user.userId(), user.role()));
    }

    @PatchMapping("/{id}/primary")
    public ResponseEntity<PrimaryResponse> primary(@PathVariable UUID id,
            @Valid @RequestBody PrimaryRequest request, @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(documents.selectPrimary(id, user.userId(), user.role(), request));
    }

    @GetMapping("/{id}/analysis")
    public ResponseEntity<AnalysisReview> analysis(@PathVariable UUID id,
            @RequestParam(required = false) UUID analysisId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(analyses.review(id, analysisId, user.userId(), user.role()));
    }

    @PostMapping("/{id}/reanalyze")
    public ResponseEntity<AnalysisSummary> reanalyze(@PathVariable UUID id,
            @Valid @RequestBody ReanalysisRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        AnalysisSummary result = analyses.reanalyze(id, user.userId(), user.role(), request);
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/cvs/" + id + "/analysis?analysisId=" + result.id()))
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @PutMapping("/{id}/analysis")
    public ResponseEntity<com.recruitai.candidate.api.CandidateAnalysisProfileAccess.CandidateProfileSnapshot> correct(
            @PathVariable UUID id, @Valid @RequestBody CorrectionRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(analyses.correct(id, user.userId(), user.role(), request));
    }

    private static void rejectUnexpectedParts(HttpServletRequest request) {
        try {
            List<Part> parts = request.getParts().stream().toList();
            if (parts.size() != 1 || !"file".equals(parts.getFirst().getName()))
                throw new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST",
                        "Multipart upload must contain exactly one file part.");
        } catch (java.io.IOException | jakarta.servlet.ServletException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "Multipart upload is invalid.");
        }
    }

    private static <T> ResponseEntity<T> privateOk(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
