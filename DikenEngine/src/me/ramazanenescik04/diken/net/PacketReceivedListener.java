package me.ramazanenescik04.diken.net;

import java.net.InetAddress;

/**
 * UdpNetworkTransport tarafından gelen paketleri dinlemek için callback.
 */
@FunctionalInterface
public interface PacketReceivedListener {

    void onPacketReceived(NetworkPacket packet, InetAddress senderAddress, int senderPort);
}