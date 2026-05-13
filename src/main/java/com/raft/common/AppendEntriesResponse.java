package com.raft.common;

import java.io.Serializable;

public class AppendEntriesResponse implements Serializable {
    private final int term;
    private final boolean success;

    public AppendEntriesResponse(int term, boolean success) {
        this.term = term;
        this.success = success;
    }

    public int getTerm() { return term; }
    public boolean isSuccess() { return success; }
}