package io.househub.devices;

public class AdminRequiredException extends RuntimeException {

    public AdminRequiredException() {
        super("Only the admin can do this");
    }
}
