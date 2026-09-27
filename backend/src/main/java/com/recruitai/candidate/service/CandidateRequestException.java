package com.recruitai.candidate.service;

import java.util.List;

public final class CandidateRequestException extends RuntimeException {
    public record FieldProblem(String field, String code, String message) {}
    private final List<FieldProblem> fieldProblems;
    public CandidateRequestException(List<FieldProblem> fieldProblems) {
        super("Candidate profile validation failed");
        this.fieldProblems = List.copyOf(fieldProblems);
    }
    public List<FieldProblem> fieldProblems() { return fieldProblems; }
}
