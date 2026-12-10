package com.msoft.mbi.data.services;

public class ConnectionInUseException extends RuntimeException {
    public ConnectionInUseException() { super("Connection is referenced by an indicator"); }
}
