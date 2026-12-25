package io.househub.auth.error;

/** Wrong username or password, or an account that cannot sign in. The message never says which. */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        super("Invalid username or password");
    }
}
