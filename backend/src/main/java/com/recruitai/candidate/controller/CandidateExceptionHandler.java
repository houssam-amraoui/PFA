package com.recruitai.candidate.controller;

import com.recruitai.candidate.service.CandidateRequestException;
import com.recruitai.common.exception.ApiProblems;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice(assignableTypes = CandidateProfileController.class)
public class CandidateExceptionHandler {
    private final ApiProblems problems;
    public CandidateExceptionHandler(ApiProblems problems) { this.problems = problems; }
    @ExceptionHandler(CandidateRequestException.class)
    ResponseEntity<ProblemDetail> invalid(CandidateRequestException exception, HttpServletRequest request) {
        ProblemDetail problem = problems.create(request, HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Correct the indicated fields.");
        problem.setProperty("fieldErrors", exception.fieldProblems());
        return ResponseEntity.badRequest().body(problem);
    }
}
