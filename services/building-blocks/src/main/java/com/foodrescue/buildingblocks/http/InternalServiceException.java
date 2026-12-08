package com.foodrescue.buildingblocks.http;

public final class InternalServiceException extends RuntimeException {
    private final int status;
    private final String responseBody;

    public InternalServiceException(int status, String responseBody, Throwable cause) {
        super("Internal service returned HTTP " + status + ": " + responseBody, cause);
        this.status = status;
        this.responseBody = responseBody;
    }

    public int status() { return status; }
    public String responseBody() { return responseBody; }
}
