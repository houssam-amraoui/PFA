package com.recruitai.cv.service;

final class InvalidAiOutputException extends RuntimeException {
    InvalidAiOutputException() {
        super("The AI response did not contain valid CV data");
    }
}
