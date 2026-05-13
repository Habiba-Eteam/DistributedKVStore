package com.raft.server;

import com.raft.node.Node;
import com.raft.rmi.RaftNode;
import java.rmi.Naming;
import java.rmi.registry.LocateRegistry;
import java.rmi.RemoteException;

public class RaftServer {

    private static final int REGISTRY_PORT = 5000;
    private static final String HOST = "localhost";

    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Usage: java RaftServer <nodeId>");
            System.out.println("Example: java RaftServer 1");
            System.out.println("         java RaftServer 2");
            return;
        }

        try {
            int nodeId = Integer.parseInt(args[0]);

            // إنشاء RMI Registry مرة واحدة فقط (أول Node يشغله)
            try {
                LocateRegistry.createRegistry(REGISTRY_PORT);
                System.out.println("✅ RMI Registry started on port " + REGISTRY_PORT);
            } catch (Exception e) {
                // الـ Registry موجود بالفعل (عادي)
                System.out.println("ℹ️ RMI Registry already running on port " + REGISTRY_PORT);
            }

            // إنشاء الـ Node
            Node node = new Node(nodeId);

            // Bind الـ Node في الـ Registry
            String url = "rmi://" + HOST + ":" + REGISTRY_PORT + "/Node" + nodeId;
            Naming.rebind(url, node);

            System.out.println("🚀 Node " + nodeId + " started successfully.");

            // الاتصال بالـ Nodes الأخرى
            connectToOtherNodes(node, nodeId);

            System.out.println("Node " + nodeId + " is ready and waiting for connections...");

        } catch (NumberFormatException e) {
            System.out.println("❌ Error: nodeId must be a number (1, 2, or 3)");
        } catch (Exception e) {
            System.out.println("❌ Error starting Node " + args[0]);
            e.printStackTrace();
        }
    }

    private static void connectToOtherNodes(Node currentNode, int myId) {
        int connected = 0;

        for (int id = 1; id <= 3; id++) {
            if (id == myId) continue;

            try {
                String url = "rmi://" + HOST + ":" + REGISTRY_PORT + "/Node" + id;
                RaftNode other = (RaftNode) Naming.lookup(url);
                currentNode.addOtherNode(other);
                System.out.println("🔗 Node " + myId + " connected to Node " + id);
                connected++;
            } catch (Exception e) {
                // الـ Node الآخر لم يبدأ بعد، ده طبيعي
                System.out.println("⏳ Node " + myId + " will connect to Node " + id + " later");
            }
        }

        if (connected > 0) {
            System.out.println("✅ Node " + myId + " connected to " + connected + " other node(s)");
        }
    }
}