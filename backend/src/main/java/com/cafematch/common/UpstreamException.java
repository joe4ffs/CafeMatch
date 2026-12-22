package com.cafematch.common;

/** A third-party dependency (Places, AI, ...) failed or is misconfigured. */
public class UpstreamException extends RuntimeException {

    public UpstreamException(String message) {
        super(message);
    }

    public UpstreamException(String message, Throwable cause) {
        super(message, cause);
    }
}
