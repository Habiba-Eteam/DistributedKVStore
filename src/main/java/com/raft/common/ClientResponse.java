package com.raft.common;

import java.io.Serializable;

public class ClientResponse implements Serializable {
    private final boolean success;
    private final String value;
    private final String message;

    public ClientResponse(boolean success, String value, String message) {
        this.success = success;
        this.value = value;
        this.message = message;
    }

    public boolean isSuccess() { return success; }
    public String getValue() { return value; }
    public String getMessage() { return message; }
}