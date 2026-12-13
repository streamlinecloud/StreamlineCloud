package net.streamlinecloud.api.exception;

/**
 * Thrown if a server tries to start but the required software is not installed on the node
 */
public class SoftwareNotInstalledException extends RuntimeException {
    public SoftwareNotInstalledException(String message) {
        super(message);
    }
}
