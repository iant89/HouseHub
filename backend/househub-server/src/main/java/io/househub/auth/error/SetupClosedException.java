package io.househub.auth.error;

/** First-admin setup is not open: an admin already exists. Maps to 404 so the endpoint does not advertise itself. */
public class SetupClosedException extends RuntimeException {

    public SetupClosedException() {
        super("Setup is not available");
    }
}
