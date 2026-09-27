package com.recruitai.cv.service;

public class CvTextExtractionException extends RuntimeException {
    private final String code;

    CvTextExtractionException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() { return code; }
}
