package me.ramazanenescik04.diken.game.services;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.Instance;
import me.ramazanenescik04.diken.game.Node;
import me.ramazanenescik04.diken.game.World;
import me.ramazanenescik04.diken.game.event.Event;
import me.ramazanenescik04.diken.game.network.NetworkIdentity;
import me.ramazanenescik04.diken.game.network.NetworkTransform;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.net.NetworkPacket;
import me.ramazanenescik04.diken.net.PacketType;
import me.ramazanenescik04.diken.net.UdpNetworkTransport;
import me.ramazanenescik04.diken.tools.Utils;
import me.ramazanenescik04.diken.net.PacketReceivedListener;

public class NetworkManager extends Service {

    public enum Role { NONE, HOST, CLIENT }

    public final Event OnClientConnected = new Event();
    public final Event OnClientDisconnected = new Event();
    public final Event OnJoined = new Event();
    public final Event OnMessageReceived = new Event();

    private Role role = Role.NONE;
    private UUID localClientId = UUID.randomUUID();
    private UdpNetworkTransport transport;

    private final Map<UUID, ClientEndpoint> clients = new HashMap<>();
    private InetAddress serverAddress;
    private int serverPort = -1;
    private UUID serverId;

    private final Map<UUID, Node> networkedNodes = new HashMap<>();
    private final ConcurrentLinkedQueue<IncomingPacket> incomingQueue = new ConcurrentLinkedQueue<>();
    private final Map<UUID, TransformSnapshot> lastSentTransforms = new HashMap<>();

    public NetworkManager() {
        this("NetworkManager");
    }

    public NetworkManager(String name) {
        super(name);
    }
    // --- Sunucu / İstemci başlatma ---

    /**
     * Belirtilen portta sunucu olarak başlar.
     */
    public void startHost(int port) {
        stop();
        this.role = Role.HOST;
        try {
            transport = new UdpNetworkTransport(port, this::handleIncomingPacket);
            transport.open();
            DikenEngine.log("NetworkManager: Host başlatıldı, port=" + port);
        } catch (Exception e) {
            DikenEngine.errorLog("NetworkManager: Host başlatılamadı", e);
            this.role = Role.NONE;
        }
    }

    /**
     * Belirtilen sunucuya istemci olarak bağlanır.
     */
    public void startClient(String host, int port) {
        stop();
        this.role = Role.CLIENT;
        this.serverAddress = UdpNetworkTransport.resolve(host);
        this.serverPort = port;
        if (serverAddress == null) {
            this.role = Role.NONE;
            return;
        }
        try {
            transport = new UdpNetworkTransport(0, this::handleIncomingPacket);
            transport.open();
            NetworkPacket join = new NetworkPacket(PacketType.JOIN_REQUEST, localClientId, null, new byte[0]);
            transport.send(join, serverAddress, serverPort);
            DikenEngine.log("NetworkManager: İstemci başlatıldı, hedef=" + host + ":" + port);
        } catch (Exception e) {
            DikenEngine.errorLog("NetworkManager: İstemci başlatılamadı", e);
            this.role = Role.NONE;
        }
    }

    public void stop() {
        if (transport != null) {
            if (role == Role.CLIENT && serverAddress != null && serverPort > 0) {
                try {
                    NetworkPacket leave = new NetworkPacket(PacketType.LEAVE, localClientId, null, new byte[0]);
                    transport.send(leave, serverAddress, serverPort);
                } catch (Exception ignored) {}
            }
            transport.close();
            transport = null;
        }
        clients.clear();
        networkedNodes.clear();
        lastSentTransforms.clear();
        incomingQueue.clear();
        role = Role.NONE;
        serverAddress = null;
        serverPort = -1;
        serverId = null;
    }

    // --- Networked node kaydı ---

    /**
     * Bir node'un ağ üzerinden çoğaltılmasını sağlar.
     */
    public void registerNetworkedNode(Node node) {
        if (node == null) return;
        NetworkIdentity identity = node.findFirstChildOfClass(NetworkIdentity.class);
        if (identity == null) {
            identity = new NetworkIdentity();
            node.addChild(identity);
        }
        networkedNodes.put(identity.getNetworkId(), node);
        DikenEngine.log("NetworkManager: Networked node kaydedildi -> " + identity.getNetworkId());
        if (role == Role.HOST && transport != null && transport.isOpen()) {
            for (ClientEndpoint endpoint : clients.values()) {
                sendNode(node, endpoint.address, endpoint.port);
            }
        }
    }

    public void unregisterNetworkedNode(UUID networkId) {
        networkedNodes.remove(networkId);
    }

    public Node getNetworkedNode(UUID networkId) {
        return networkedNodes.get(networkId);
    }

    public Map<UUID, Node> getNetworkedNodes() {
        return new HashMap<>(networkedNodes);
    }

    // --- Paket gönderme ---

    /**
     * Bir transform güncellemesini yayınlar.
     */
    public void broadcastTransform(UUID targetNetId, int x, int y, float rotation) {
        if (transport == null || !transport.isOpen()) return;

        byte[] payload = buildTransformPayload(targetNetId, x, y, rotation);
        NetworkPacket packet = new NetworkPacket(PacketType.SYNC_TRANSFORM, localClientId, targetNetId, payload);

        if (role == Role.HOST) {
            for (ClientEndpoint ep : clients.values()) {
                transport.send(packet, ep.address, ep.port);
            }
        } else if (role == Role.CLIENT && serverAddress != null) {
            transport.send(packet, serverAddress, serverPort);
        }
    }

    /**
     * Tüm bağlı istemcilere sohbet mesajı gönderir (sunucu).
     */
    public void broadcastChat(String message, UUID senderId) {
        if (transport == null || role != Role.HOST) return;
        byte[] payload = message.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        NetworkPacket packet = new NetworkPacket(PacketType.CHAT_MESSAGE, senderId, null, payload);
        for (ClientEndpoint ep : clients.values()) {
            transport.send(packet, ep.address, ep.port);
        }
    }

    // --- Update (ana oyun döngüsünde çağrılır) ---

    @Override
    public void update(World world, DikenEngine engine) {
        super.update(world, engine);

        IncomingPacket pkt;
        while ((pkt = incomingQueue.poll()) != null) {
            handlePacketInternal(world, pkt.packet, pkt.address, pkt.port);
        }

        if (role == Role.HOST) {
            syncHostTransforms(world);
        } else if (role == Role.CLIENT) {
            syncClientTransforms(world);
        }
    }

    // --- İç paket işleme ---

    private void handleIncomingPacket(NetworkPacket packet, InetAddress address, int port) {
        incomingQueue.add(new IncomingPacket(packet, address, port));
    }

    private void handlePacketInternal(World world, NetworkPacket packet, InetAddress address, int port) {
        if (role == Role.HOST && packet.type != PacketType.JOIN_REQUEST
                && !isKnownClient(packet.senderId, address, port)) return;
        if (role == Role.CLIENT && (!address.equals(serverAddress) || port != serverPort
                || (serverId != null && !serverId.equals(packet.senderId)))) return;

        switch (packet.type) {
            case JOIN_REQUEST -> handleJoinRequest(world, packet, address, port);
            case JOIN_ACCEPT -> handleJoinAccept(packet);
            case JOIN_REJECT -> DikenEngine.log("NetworkManager: Katılım reddedildi.");
            case LEAVE -> handleLeave(world, packet, address, port);
            case SYNC_TRANSFORM -> handleSyncTransform(world, packet);
            case CHAT_MESSAGE -> handleChatMessage(packet);
            case SPAWN_NODE -> handleSpawnNode(world, packet);
            case DESTROY_NODE -> handleDestroyNode(world, packet);
            case PING -> handlePing(packet, address, port);
            case PONG -> DikenEngine.log("NetworkManager: PONG alındı.");
            default -> DikenEngine.log("NetworkManager: Bilinmeyen paket türü: " + packet.type);
        }
    }

    private boolean isKnownClient(UUID clientId, InetAddress address, int port) {
        ClientEndpoint endpoint = clients.get(clientId);
        return endpoint != null && endpoint.address.equals(address) && endpoint.port == port;
    }

    private void handleJoinRequest(World world, NetworkPacket packet, InetAddress address, int port) {
        if (role != Role.HOST) return;
        UUID clientId = UUID.randomUUID();
        clients.put(clientId, new ClientEndpoint(clientId, address, port));

        byte[] payload = clientId.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        NetworkPacket accept = new NetworkPacket(PacketType.JOIN_ACCEPT, localClientId, clientId, payload);
        transport.send(accept, address, port);

        sendInitialScene(world, address, port);

        DikenEngine.log("NetworkManager: İstemci bağlandı -> " + clientId + " (" + address.getHostAddress() + ":" + port + ")");
        OnClientConnected.FireEvent(clientId);
    }

    private void handleJoinAccept(NetworkPacket packet) {
        if (role != Role.CLIENT) return;
        if (packet.senderId == null || packet.payload.length == 0) return;
        serverId = packet.senderId;
        String idStr = new String(packet.payload, java.nio.charset.StandardCharsets.UTF_8);
        try { localClientId = UUID.fromString(idStr); }
        catch (IllegalArgumentException ignored) { return; }
        DikenEngine.log("NetworkManager: Sunucuya katıldık, clientId=" + localClientId);
        OnJoined.FireEvent(localClientId);
    }

    private void handleLeave(World world, NetworkPacket packet, InetAddress address, int port) {
        if (role == Role.HOST) {
            UUID clientId = packet.senderId;
            if (!isKnownClient(clientId, address, port)) return;
            clients.remove(clientId);
            removeOwnedNodes(world != null ? world.getWorkspace() : null, clientId);
            OnClientDisconnected.FireEvent(clientId);
            DikenEngine.log("NetworkManager: İstemci ayrıldı -> " + clientId);
        }
    }

    private void removeOwnedNodes(Node current, UUID clientId) {
        if (current == null) return;
        for (Node child : new ArrayList<>(current.getChildren())) {
            if (child instanceof Instance instance) {
                NetworkIdentity identity = instance.findFirstChildOfClass(NetworkIdentity.class);
                if (identity != null && clientId.equals(identity.getOwnerId())) {
                    NetworkPacket destroy = new NetworkPacket(PacketType.DESTROY_NODE, localClientId,
                            identity.getNetworkId(), new byte[0]);
                    for (ClientEndpoint endpoint : clients.values()) {
                        transport.send(destroy, endpoint.address, endpoint.port);
                    }
                    instance.removeNode();
                    networkedNodes.remove(identity.getNetworkId());
                    lastSentTransforms.remove(identity.getNetworkId());
                } else {
                    removeOwnedNodes(child, clientId);
                }
            } else {
                removeOwnedNodes(child, clientId);
            }
        }
    }

    // --- Transform senkronizasyonu ---

    private void syncHostTransforms(World world) {
        if (world == null || world.getWorkspace() == null) return;
        List<Instance> collidables = new ArrayList<>();
        collectNetworkedInstances(world.getWorkspace(), collidables);

        for (Instance inst : collidables) {
            NetworkIdentity id = inst.findFirstChildOfClass(NetworkIdentity.class);
            if (id == null) continue;
            UUID netId = id.getNetworkId();
            networkedNodes.put(netId, inst);

            TransformSnapshot snap = new TransformSnapshot(inst.getX(), inst.getY(), inst.getRotation());
            TransformSnapshot last = lastSentTransforms.get(netId);
            if (last != null && last.equals(snap)) continue;

            lastSentTransforms.put(netId, snap);
            broadcastTransform(netId, inst.getX(), inst.getY(), inst.getRotation());
        }
    }

    private void syncClientTransforms(World world) {
        if (world == null || world.getWorkspace() == null) return;
        List<Instance> collidables = new ArrayList<>();
        collectNetworkedInstances(world.getWorkspace(), collidables);

        for (Instance inst : collidables) {
            NetworkIdentity id = inst.findFirstChildOfClass(NetworkIdentity.class);
            if (id == null || (id.isOwnerOnly() && !id.isOwner(localClientId))) continue;
            UUID netId = id.getNetworkId();
            networkedNodes.put(netId, inst);

            TransformSnapshot snap = new TransformSnapshot(inst.getX(), inst.getY(), inst.getRotation());
            TransformSnapshot last = lastSentTransforms.get(netId);
            if (last != null && last.equals(snap)) continue;

            lastSentTransforms.put(netId, snap);
            broadcastTransform(netId, inst.getX(), inst.getY(), inst.getRotation());
        }
    }

    private void collectNetworkedInstances(Node current, List<Instance> out) {
        if (current instanceof Instance inst && inst.findFirstChildOfClass(NetworkIdentity.class) != null) {
            out.add(inst);
        }
        for (Node child : current.getChildren()) {
            collectNetworkedInstances(child, out);
        }
    }

    private void sendInitialScene(World world, InetAddress address, int port) {
        if (world == null || world.getWorkspace() == null) return;
        List<Instance> instances = new ArrayList<>();
        collectNetworkedInstances(world.getWorkspace(), instances);
        for (Instance instance : instances) {
            if (hasNetworkedInstanceAncestor(instance)) continue;
            NetworkIdentity identity = instance.findFirstChildOfClass(NetworkIdentity.class);
            if (identity != null) {
                networkedNodes.put(identity.getNetworkId(), instance);
                sendNode(instance, address, port);
            }
        }
    }

    private boolean hasNetworkedInstanceAncestor(Instance instance) {
        Node ancestor = instance.getParent();
        while (ancestor instanceof Instance parentInstance) {
            if (parentInstance.findFirstChildOfClass(NetworkIdentity.class) != null) return true;
            ancestor = parentInstance.getParent();
        }
        return false;
    }

    private void sendNode(Node node, InetAddress address, int port) {
        if (transport == null || !transport.isOpen()) return;
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream();
             DataOutputStream out = new DataOutputStream(bytes)) {
            Node.saveNode(node, out);
            NetworkIdentity identity = node.findFirstChildOfClass(NetworkIdentity.class);
            UUID networkId = identity != null ? identity.getNetworkId() : null;
            NetworkPacket packet = new NetworkPacket(PacketType.SPAWN_NODE, localClientId, networkId, bytes.toByteArray());
            transport.send(packet, address, port);
        } catch (IOException e) {
            DikenEngine.errorLog("NetworkManager: Node serialization failed", e);
        }
    }

    @Override
    public boolean showStudio() {
        return true;
    }

    // --- Yardımcı sınıflar ---

    private static class ClientEndpoint {
        final UUID id;
        final InetAddress address;
        final int port;

        ClientEndpoint(UUID id, InetAddress address, int port) {
            this.id = id;
            this.address = address;
            this.port = port;
        }
    }

    private static class IncomingPacket {
        final NetworkPacket packet;
        final InetAddress address;
        final int port;

        IncomingPacket(NetworkPacket packet, InetAddress address, int port) {
            this.packet = packet;
            this.address = address;
            this.port = port;
        }
    }

    private static class TransformSnapshot {
        final int x, y;
        final float rotation;

        TransformSnapshot(int x, int y, float rotation) {
            this.x = x;
            this.y = y;
            this.rotation = rotation;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof TransformSnapshot s)) return false;
            return s.x == x && s.y == y && Float.compare(s.rotation, rotation) == 0;
        }

        @Override
        public int hashCode() {
            int result = x;
            result = 31 * result + y;
            result = 31 * result + Float.floatToIntBits(rotation);
            return result;
        }
    }

    private static byte[] buildTransformPayload(UUID targetNetId, int x, int y, float rotation) {
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(bos)) {
            out.writeUTF(targetNetId.toString());
            out.writeInt(x);
            out.writeInt(y);
            out.writeFloat(rotation);
        } catch (IOException ignored) {}
        return bos.toByteArray();
    }
    private void handleSyncTransform(World world, NetworkPacket packet) {
        if (packet.targetNetId == null || packet.payload.length < 18) return;

        try (ByteArrayInputStream bis = new ByteArrayInputStream(packet.payload);
             DataInputStream in = new DataInputStream(bis)) {
            UUID targetNetId = UUID.fromString(in.readUTF());
            if (!targetNetId.equals(packet.targetNetId)) return;
            int x = in.readInt();
            int y = in.readInt();
            float rotation = in.readFloat();
            if (!Float.isFinite(rotation)) return;

            Node node = findNetworkedNode(world, targetNetId);
            if (node instanceof Instance inst) {
                NetworkIdentity identity = inst.findFirstChildOfClass(NetworkIdentity.class);
                if (identity == null || !identity.getNetworkId().equals(targetNetId)) return;
                if (role == Role.HOST && identity.isOwnerOnly() && !identity.isOwner(packet.senderId)) return;
                NetworkTransform nt = node.findFirstChildOfClass(NetworkTransform.class);
                if (nt != null) {
                    nt.setX(x);
                    nt.setY(y);
                    nt.setRotation(rotation);
                }
                inst.setX(x);
                inst.setY(y);
                inst.setRotation(rotation);
            }
        } catch (IOException e) {
            DikenEngine.errorLog("NetworkManager: SYNC_TRANSFORM parse hatası", e);
        }
    }

    private void handleChatMessage(NetworkPacket packet) {
        String msg = new String(packet.payload, java.nio.charset.StandardCharsets.UTF_8);
        DikenEngine.log("NetworkChat [" + packet.senderId + "]: " + msg);
        OnMessageReceived.FireEvent(packet.senderId, msg);
    }

    private void handleSpawnNode(World world, NetworkPacket packet) {
        if (role != Role.CLIENT || world == null || world.getWorkspace() == null || packet.payload.length == 0) return;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(packet.payload))) {
            Node node = Node.loadNode(in, World.WORLD_IO_VERSION);
            if (!(node instanceof Instance instance)) return;
            NetworkIdentity identity = instance.findFirstChildOfClass(NetworkIdentity.class);
            if (identity == null || (packet.targetNetId != null && !packet.targetNetId.equals(identity.getNetworkId()))) return;
            Node existing = findNetworkedNode(world, identity.getNetworkId());
            if (existing != null) return;
            Node sameInstance = world.getRoot().findFirstChildByNetId(instance.getNetId());
            if (sameInstance instanceof Instance existingInstance) {
                NetworkIdentity existingIdentity = existingInstance.findFirstChildOfClass(NetworkIdentity.class);
                if (existingIdentity != null) {
                    existingIdentity.setNetworkId(identity.getNetworkId());
                    existingIdentity.setOwnerId(identity.getOwnerId());
                    existingIdentity.setOwnerOnly(identity.isOwnerOnly());
                    existingInstance.setX(instance.getX());
                    existingInstance.setY(instance.getY());
                    existingInstance.setRotation(instance.getRotation());
                    networkedNodes.put(identity.getNetworkId(), existingInstance);
                    return;
                }
            }
            world.getWorkspace().addChild(instance);
            networkedNodes.put(identity.getNetworkId(), instance);
        } catch (IOException | RuntimeException e) {
            DikenEngine.errorLog("NetworkManager: SPAWN_NODE parse error", e);
        }
    }

    private void handleDestroyNode(World world, NetworkPacket packet) {
        if (role != Role.CLIENT || packet.targetNetId == null) return;
        Node node = findNetworkedNode(world, packet.targetNetId);
        if (node instanceof Instance) {
            node.removeNode();
            networkedNodes.remove(packet.targetNetId);
            lastSentTransforms.remove(packet.targetNetId);
        }
    }

    private Node findNetworkedNode(World world, UUID networkId) {
        if (networkId == null) return null;
        Node cached = networkedNodes.get(networkId);
        if (cached != null) return cached;
        if (world == null) return null;
        for (Node node : world.getAllNodes()) {
            if (node instanceof Instance instance) {
                NetworkIdentity identity = instance.findFirstChildOfClass(NetworkIdentity.class);
                if (identity != null && networkId.equals(identity.getNetworkId())) {
                    networkedNodes.put(networkId, instance);
                    return instance;
                }
            }
        }
        return null;
    }

    private void handlePing(NetworkPacket packet, InetAddress address, int port) {
        if (role == Role.HOST) {
            NetworkPacket pong = new NetworkPacket(PacketType.PONG, null, packet.senderId, packet.payload);
            transport.send(pong, address, port);
        }
    }

    public Role getRole() {
        return role;
    }

    public UUID getLocalClientId() {
        return localClientId;
    }

    public int getClientCount() {
        return clients.size();
    }
    
    @Override
	public List<SettingCategory> getNodeSettings() {
		return Utils.listAdd(super.getNodeSettings(), SettingCategory.createSettingCategory("network", "NetworkService", 11, 3));
	}
}
