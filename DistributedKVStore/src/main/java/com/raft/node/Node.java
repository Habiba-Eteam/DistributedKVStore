package com.raft.node;

import com.raft.common.*;
import com.raft.rmi.RaftNode;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;

public class Node extends UnicastRemoteObject implements RaftNode {

    private final int nodeId;
    private int currentTerm = 0;
    private int votedFor = -1;
    private int leaderId = -1;

    private final List<LogEntry> log = new ArrayList<>();
    private int commitIndex = 0;
    private int lastApplied = 0;

    private Role role = Role.FOLLOWER;

    private final Map<String, String> store = new HashMap<>();
    private final List<RaftNode> otherNodes = new ArrayList<>();

    private Timer electionTimer;
    private Timer heartbeatTimer;
    private final Random random = new Random();

    private final int electionTimeoutMin = 300;
    private final int electionTimeoutMax = 500;

    public Node(int nodeId) throws RemoteException {
        super();
        this.nodeId = nodeId;
        log.add(new LogEntry(0, null, null)); // dummy entry
        resetElectionTimer();
    }

    private synchronized void resetElectionTimer() {
        if (electionTimer != null) electionTimer.cancel();

        electionTimer = new Timer(true);
        int timeout = electionTimeoutMin + random.nextInt(electionTimeoutMax - electionTimeoutMin);

        electionTimer.schedule(new TimerTask() {
            @Override
            public void run() {
                if (role != Role.LEADER) {
                    startElection();
                }
            }
        }, timeout);
    }

    private synchronized void startElection() {
        if (role == Role.LEADER) return;

        currentTerm++;
        role = Role.CANDIDATE;
        votedFor = nodeId;
        leaderId = -1;

        int lastLogIndex = log.size() - 1;
        int lastLogTerm = log.get(lastLogIndex).getTerm();

        System.out.println("Node " + nodeId + " → Election started (Term " + currentTerm + ")");

        int votes = 1; // vote for self

        // Single node mode
        if (otherNodes.isEmpty()) {
            becomeLeader();
            return;
        }

        for (RaftNode peer : otherNodes) {
            try {
                RequestVoteArgs args = new RequestVoteArgs(currentTerm, nodeId, lastLogIndex, lastLogTerm);
                RequestVoteResponse resp = peer.requestVote(args);

                if (resp.getTerm() > currentTerm) {
                    currentTerm = resp.getTerm();
                    convertToFollower();
                    return;
                }

                if (resp.isVoteGranted()) votes++;
            } catch (Exception ignored) {}
        }

        if (votes >= 2) {
            becomeLeader();
        } else {
            convertToFollower();
        }
    }

    private void becomeLeader() {
        role = Role.LEADER;
        leaderId = nodeId;
        System.out.println("🎉 Node " + nodeId + " BECAME LEADER for Term " + currentTerm + " 🎉");

        if (electionTimer != null) electionTimer.cancel();
        startHeartbeat();
    }

    private void startHeartbeat() {
        if (heartbeatTimer != null) heartbeatTimer.cancel();

        heartbeatTimer = new Timer(true);
        heartbeatTimer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                sendHeartbeats();
            }
        }, 0, 100);
    }

    private void sendHeartbeats() {
        for (RaftNode peer : otherNodes) {
            try {
                AppendEntriesArgs args = new AppendEntriesArgs(currentTerm, nodeId,
                        log.size() - 1, log.get(log.size() - 1).getTerm(),
                        Collections.emptyList(), commitIndex);
                peer.appendEntries(args);
            } catch (Exception ignored) {}
        }
    }

    private synchronized void convertToFollower() {
        role = Role.FOLLOWER;
        votedFor = -1;
        resetElectionTimer();
    }

    // ====================== Client Operations ======================
    @Override
    public synchronized ClientResponse clientRequest(ClientRequest request) throws RemoteException {
        if (role != Role.LEADER) {
            return new ClientResponse(false, null, "I am not the leader. Current leader is Node " + leaderId);
        }

        if (request.getType().equals("GET")) {
            String value = store.get(request.getKey());
            return new ClientResponse(true, value, value != null ? "OK" : "Key not found");
        }

        if (request.getType().equals("PUT")) {
            LogEntry entry = new LogEntry(currentTerm, request.getKey(), request.getValue());
            log.add(entry);

            System.out.println("Leader (Node " + nodeId + ") appended: " + request.getKey() + " = " + request.getValue());

            boolean replicated = replicateLogEntry(log.size() - 1);

            if (replicated) {
                commitIndex = log.size() - 1;
                applyLogEntry(log.size() - 1);
                System.out.println("✅ Committed: " + request.getKey() + " = " + request.getValue());
                return new ClientResponse(true, null, "OK");
            } else {
                log.remove(log.size() - 1);
                return new ClientResponse(false, null, "Replication failed");
            }
        }

        return new ClientResponse(false, null, "Unknown command");
    }

    private boolean replicateLogEntry(int logIndex) {
        if (otherNodes.isEmpty()) return true;

        int acknowledgments = 1; // self

        for (RaftNode peer : otherNodes) {
            try {
                List<LogEntry> entries = Collections.singletonList(log.get(logIndex));
                AppendEntriesArgs args = new AppendEntriesArgs(
                        currentTerm, nodeId, logIndex - 1,
                        log.get(logIndex - 1).getTerm(), entries, commitIndex);

                AppendEntriesResponse resp = peer.appendEntries(args);
                if (resp.isSuccess()) acknowledgments++;
            } catch (Exception ignored) {}
        }

        return acknowledgments >= 2;
    }

    private void applyLogEntry(int index) {
        if (index > lastApplied) {
            LogEntry entry = log.get(index);
            if (entry.getKey() != null && entry.getValue() != null) {
                store.put(entry.getKey(), entry.getValue());
            }
            lastApplied = index;
        }
    }

    // ====================== Raft RPC Methods ======================
    @Override
    public synchronized RequestVoteResponse requestVote(RequestVoteArgs args) throws RemoteException {
        if (args.getTerm() > currentTerm) {
            currentTerm = args.getTerm();
            convertToFollower();
        }

        boolean grant = (args.getTerm() >= currentTerm) &&
                (votedFor == -1 || votedFor == args.getCandidateId());

        if (grant) {
            votedFor = args.getCandidateId();
            resetElectionTimer();
        }

        return new RequestVoteResponse(currentTerm, grant);
    }

    @Override
    public synchronized AppendEntriesResponse appendEntries(AppendEntriesArgs args) throws RemoteException {
        if (args.getTerm() > currentTerm) {
            currentTerm = args.getTerm();
            convertToFollower();
            leaderId = args.getLeaderId();
        } else if (args.getTerm() == currentTerm && role != Role.LEADER) {
            leaderId = args.getLeaderId();
            resetElectionTimer();
        }

        // Apply entries if any
        if (!args.getEntries().isEmpty()) {
            for (LogEntry entry : args.getEntries()) {
                log.add(entry);
                applyLogEntry(log.size() - 1);
            }
            commitIndex = Math.max(commitIndex, args.getLeaderCommit());
        }

        return new AppendEntriesResponse(currentTerm, true);
    }

    @Override
    public int getNodeId() throws RemoteException { return nodeId; }

    @Override
    public int getLeaderId() throws RemoteException { return leaderId; }

    @Override
    public boolean isLeader() throws RemoteException { return role == Role.LEADER; }

    public void addOtherNode(RaftNode node) {
        otherNodes.add(node);
    }
}