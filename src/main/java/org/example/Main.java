package com.raft;

import com.raft.server.RaftServer;

public class Main {

    public static void main(String[] args) {
        System.out.println("Starting Distributed Key-Value Store with Raft...");
        RaftServer.main(args);
    }
}