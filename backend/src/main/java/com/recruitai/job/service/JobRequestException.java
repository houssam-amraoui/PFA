package com.recruitai.job.service;

import java.util.List;

public final class JobRequestException extends RuntimeException {
    public record FieldProblem(String field, String code, String message) {}
    private final List<FieldProblem> fieldProblems;

    public JobRequestException(List<FieldProblem> fieldProblems) {
        super("Job validation failed");
        this.fieldProblems = List.copyOf(fieldProblems);
    }

    public List<FieldProblem> fieldProblems() { return fieldProblems; }
}
