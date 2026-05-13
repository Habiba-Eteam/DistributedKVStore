package com.raft.rmi;

import com.raft.common.*;
import java.rmi.Remote;
import java.rmi.RemoteException;

public interface RaftNode extends Remote {

    // ============== Leader Election ==============
    RequestVoteResponse requestVote(RequestVoteArgs args) throws RemoteException;

    // ============== Heartbeat + Log Replication ==============
    AppendEntriesResponse appendEntries(AppendEntriesArgs args) throws RemoteException;

    // ============== Client Operations ==============
    ClientResponse clientRequest(ClientRequest request) throws RemoteException;

    // ============== Helper Methods ==============
    /**
     * يرجع ID الـ Node (مثلاً 1 أو 2 أو 3)
     */
    int getNodeId() throws RemoteException;

    /**
     * يرجع الـ Leader الحالي (لو الـ Node مش Leader هيرجع ID الـ Leader)
     */
    int getLeaderId() throws RemoteException;

    /**
     * للـ Client عشان يعرف مين الـ Leader
     */
    boolean isLeader() throws RemoteException;
}