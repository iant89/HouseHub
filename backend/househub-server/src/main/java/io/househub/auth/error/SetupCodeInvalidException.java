package io.househub.auth.error;

public class SetupCodeInvalidException extends RuntimeException {

    public SetupCodeInvalidException() {
        super("The setup code is not valid or has expired");
    }
}
