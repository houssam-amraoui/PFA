package com.recruitai.job.controller;

import com.recruitai.common.exception.ApiProblems;
import com.recruitai.job.service.JobRequestException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = JobController.class)
public class JobExceptionHandler {
    private final ApiProblems problems;

    public JobExceptionHandler(ApiProblems problems) {
        this.problems = problems;
    }

    @ExceptionHandler(JobRequestException.class)
    ResponseEntity<ProblemDetail> invalid(JobRequestException exception,
            HttpServletRequest request) {
        ProblemDetail problem = problems.create(request, HttpStatus.BAD_REQUEST,
                "VALIDATION_ERROR", "Correct the indicated fields.");
        problem.setProperty("fieldErrors", exception.fieldProblems());
        return ResponseEntity.badRequest().body(problem);
    }
}
