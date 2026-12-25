package io.househub.devices;

public class DeviceNotFoundException extends RuntimeException {

    public DeviceNotFoundException() {
        super("Device not found");
    }
}
