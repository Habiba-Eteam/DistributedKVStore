package com.raft.client;

import com.raft.common.*;
import com.raft.rmi.RaftNode;
import java.rmi.Naming;
import java.util.Arrays;
import java.util.Scanner;

public class Client {

    private static final String REGISTRY_HOST = "localhost";
    private static final int REGISTRY_PORT = 5000;
    private static RaftNode leader = null;

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.println("=== Raft Key-Value Store Client ===");

        try {
            findLeader();

            while (true) {
                System.out.priشntln("\nEnter command (PUT key value / GET key / exit):");
                String line = scanner.nextLine().trim();

                if (line.equalsIgnoreCase("exit")) break;

                String[] parts = line.split("\\s+");
                if (parts.length == 0) continue;

                String cmd = parts[0].toUpperCase();

                try {
                    if (cmd.equals("PUT") && parts.length >= 3) {
                        String key = parts[1];
                        String value = String.join(" ", Arrays.copyOfRange(parts, 2, parts.length));
                        sendPut(key, value);
                    }
                    else if (cmd.equals("GET") && parts.length >= 2) {
                        String key = parts[1];
                        sendGet(key);
                    }
                    else {
                        System.out.println("Invalid command. Use: PUT key value  or  GET key");
                    }
                } catch (Exception e) {
                    System.out.println("Connection error: " + e.getMessage());
                    findLeader(); // retry finding leader
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void findLeader() throws Exception {
        System.out.println("Discovering current leader...");

        for (int id = 1; id <= 3; id++) {
            try {
                String url = "rmi://" + REGISTRY_HOST + ":" + REGISTRY_PORT + "/Node" + id;
                RaftNode node = (RaftNode) Naming.lookup(url);

                if (node.isLeader()) {
                    leader = node;
                    System.out.println("✅ Connected to Leader: Node " + id);
                    return;
                } else {
                    int leaderId = node.getLeaderId();
                    if (leaderId != -1) {
                        String leaderUrl = "rmi://" + REGISTRY_HOST + ":" + REGISTRY_PORT + "/Node" + leaderId;
                        leader = (RaftNode) Naming.lookup(leaderUrl);
                        System.out.println("✅ Connected to Leader: Node " + leaderId);
                        return;
                    }
                }
            } catch (Exception ignored) {}
        }
        System.out.println("⚠️ Could not find leader, retrying...");
        Thread.sleep(1000);
        findLeader();
    }

    private static void sendPut(String key, String value) throws Exception {
        ClientRequest req = new ClientRequest("PUT", key, value);
        ClientResponse res = leader.clientRequest(req);

        if (res.isSuccess()) {
            System.out.println("✅ PUT successful: " + key + " = " + value);
        } else {
            System.out.println("❌ PUT failed: " + res.getMessage());
        }
    }

    private static void sendGet(String key) throws Exception {
        ClientRequest req = new ClientRequest("GET", key, null);
        ClientResponse res = leader.clientRequest(req);

        if (res.isSuccess()) {
            if (res.getValue() != null) {
                System.out.println("✅ GET successful → " + key + " = " + res.getValue());
            } else {
                System.out.println("✅ GET successful → " + key + " = null (Key not found)");
            }
        } else {
            System.out.println("❌ GET failed: " + res.getMessage());
        }
    }
}