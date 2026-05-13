package com.raft.common;

import java.io.Serializable;

public class ClientRequest implements Serializable {
    private final String type; // "PUT" or "GET"
    private final String key;
    private final String value;

    public ClientRequest(String type, String key, String value) {
        this.type = type;
        this.key = key;
        this.value = value;
    }

    public String getType() { return type; }
    public String getKey() { return key; }
    public String getValue() { return value; }
}