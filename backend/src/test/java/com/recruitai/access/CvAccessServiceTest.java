package com.recruitai.access;

import com.recruitai.access.service.CvAccessService;
import com.recruitai.access.service.CvDeletionCoordinator;
import com.recruitai.application.api.ApplicationCvAccess;
import com.recruitai.common.audit.AuditRecorder;
import com.recruitai.common.exception.ApiException;
import com.recruitai.cv.api.CvDocumentOperations;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CvAccessServiceTest {
    @Mock CvDocumentOperations cvs;
    @Mock ApplicationCvAccess applications;
    @Mock AuditRecorder audits;
    @Mock CvDeletionCoordinator deletionCoordinator;
    private CvAccessService service;
    private UUID userId;
    private UUID cvId;

    @BeforeEach
    void setUp() { service = new CvAccessService(cvs, applications, audits, deletionCoordinator); userId = UUID.randomUUID(); cvId = UUID.randomUUID(); }

    @Test
    void recruiterRequiresExactApplicationRelationshipBeforeDownload() {
        UUID applicationId = UUID.randomUUID();
        when(applications.canCompanyMemberDownload(userId, applicationId, cvId)).thenReturn(false);

        assertThatThrownBy(() -> service.download(cvId, userId, "RECRUITER", applicationId, null))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> org.assertj.core.api.Assertions.assertThat(((ApiException) error).status().value()).isEqualTo(404));
        verifyNoInteractions(cvs, audits);
    }

    @Test
    void authorizedRecruiterDownloadIsAuditedWithoutDocumentContent() {
        UUID applicationId = UUID.randomUUID();
        var descriptor = new CvDocumentOperations.CvDownloadDescriptor(cvId, "resume.pdf", "application/pdf", 6, "key.pdf");
        when(applications.canCompanyMemberDownload(userId, applicationId, cvId)).thenReturn(true);
        when(cvs.authorizedDownload(cvId)).thenReturn(descriptor);
        when(cvs.content("key.pdf")).thenReturn(new ByteArrayResource("secret".getBytes()));

        service.download(cvId, userId, "RECRUITER", applicationId, null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, ?>> metadata = ArgumentCaptor.forClass(Map.class);
        verify(audits).record(eq(userId), eq("CV_DOWNLOADED"), eq("CV"), eq(cvId), metadata.capture());
        org.assertj.core.api.Assertions.assertThat(metadata.getValue())
                .containsKeys("actorRole", "accessType", "applicationId")
                .doesNotContainKeys("filename", "storageKey", "content");
    }

    @Test
    void retainedCvDeletionIsDelegatedAsGuardedMutation() {
        when(deletionCoordinator.markAndDetach(cvId, userId, "CANDIDATE", 2))
                .thenThrow(new ApiException(org.springframework.http.HttpStatus.CONFLICT,
                        "CV_RETAINED_BY_APPLICATION", "retained"));

        assertThatThrownBy(() -> service.delete(cvId, userId, "CANDIDATE", 2))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> org.assertj.core.api.Assertions.assertThat(((ApiException) error).code())
                        .isEqualTo("CV_RETAINED_BY_APPLICATION"));
    }
}
