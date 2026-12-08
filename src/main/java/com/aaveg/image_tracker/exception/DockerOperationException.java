package com.aaveg.image_tracker.exception;

public class DockerOperationException extends RuntimeException {
    public DockerOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
