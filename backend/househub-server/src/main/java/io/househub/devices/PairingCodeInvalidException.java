package io.househub.devices;

public class PairingCodeInvalidException extends RuntimeException {

    public PairingCodeInvalidException() {
        super("The pairing code is not valid, has been used, or has expired");
    }
}
