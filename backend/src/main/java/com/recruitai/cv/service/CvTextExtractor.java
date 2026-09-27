package com.recruitai.cv.service;

interface CvTextExtractor {
    boolean supports(String mimeType);
    String extract(byte[] content);
}
