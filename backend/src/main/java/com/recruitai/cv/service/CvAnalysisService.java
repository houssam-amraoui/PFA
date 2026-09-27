package com.recruitai.cv.service;

import com.recruitai.candidate.api.CandidateAnalysisProfileAccess.CandidateProfileSnapshot;
import com.recruitai.cv.dto.CvDtos.AnalysisReview;
import com.recruitai.cv.dto.CvDtos.AnalysisSummary;
import com.recruitai.cv.dto.CvDtos.CorrectionRequest;
import com.recruitai.cv.dto.CvDtos.ReanalysisRequest;
import java.util.UUID;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;

@Service
public class CvAnalysisService {
    private final CvAnalysisTransactions transactions;
    private final CvAnalysisDispatcher dispatcher;

    CvAnalysisService(CvAnalysisTransactions transactions, CvAnalysisDispatcher dispatcher) {
        this.transactions = transactions;
        this.dispatcher = dispatcher;
    }

    public AnalysisReview review(UUID cvId, UUID analysisId, UUID userId, String role) {
        return transactions.review(cvId, analysisId, userId, role);
    }

    public AnalysisSummary reanalyze(UUID cvId, UUID userId, String role, ReanalysisRequest request) {
        AnalysisSummary result = transactions.createAttempt(cvId, userId, role, request.version());
        try { dispatcher.dispatch(result.id()); }
        catch (TaskRejectedException ignored) { /* Persisted PENDING work remains recoverable. */ }
        return result;
    }

    public CandidateProfileSnapshot correct(UUID cvId, UUID userId, String role, CorrectionRequest request) {
        return transactions.correct(cvId, userId, role, request);
    }
}
