package com.cafematch.common;

/** An upstream API's daily quota is used up (HTTP 429): nothing to retry until it resets. */
public class QuotaExceededException extends UpstreamException {

    public QuotaExceededException(String message) {
        super(message);
    }
}
