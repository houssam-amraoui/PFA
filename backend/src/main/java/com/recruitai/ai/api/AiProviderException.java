package com.recruitai.ai.api;

public final class AiProviderException extends RuntimeException {
    private final String code;
    private final boolean retryable;

    public AiProviderException(String code, boolean retryable) {
        super("AI provider request failed");
        this.code = code;
        this.retryable = retryable;
    }

    public String code() { return code; }
    public boolean retryable() { return retryable; }
}
