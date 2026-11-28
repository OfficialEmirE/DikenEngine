package me.ramazanenescik04.diken.net;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.UUID;

import me.ramazanenescik04.diken.DikenEngine;

/**
 * UDP tabanlı ağ taşıma katmanı. Sunucu ve istemci her ikisi de
 * bu sınıfı kullanarak paket gönderip alabilir.
 *
 * <p>UDP, oyun konum güncellemeleri gibi yüksek sıklıkta, küçük veri
 * taşıyan mesajlar için uygundur. Garantili teslimat mecburi değildir.
 */
public class UdpNetworkTransport implements NetworkTransport {

    private final int port;
    private DatagramSocket socket;
    private volatile boolean running = false;
    private Thread receiveThread;

    private final PacketReceivedListener listener;

    public UdpNetworkTransport(int port, PacketReceivedListener listener) {
        this.port = port;
        this.listener = listener;
    }

    @Override
    public void open() throws SocketException {
        socket = new DatagramSocket(port);
        running = true;
        receiveThread = new Thread(this::receiveLoop, "UdpNetworkTransport-Receive");
        receiveThread.setDaemon(true);
        receiveThread.start();
    }

    @Override
    public void close() {
        running = false;
        if (receiveThread != null) {
            receiveThread.interrupt();
        }
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }

    @Override
    public boolean isOpen() {
        return socket != null && !socket.isClosed();
    }

    @Override
    public void send(NetworkPacket packet, InetAddress address, int remotePort) {
        if (!isOpen() || address == null) {
            return;
        }
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             DataOutputStream out = new DataOutputStream(bos)) {
            packet.write(out);
            byte[] data = bos.toByteArray();
            DatagramPacket dp = new DatagramPacket(data, data.length, address, remotePort);
            socket.send(dp);
        } catch (IOException e) {
            DikenEngine.errorLog("UDP send error: " + e.getMessage());
        }
    }

    @Override
    public void send(NetworkPacket packet) {
        // Broadcast yok; hedef adres gereklidir. Alt sınıflar veya çağıranlar
        // adresli versiyonu kullanmalıdır.
    }

    private void receiveLoop() {
        byte[] buffer = new byte[65535];
        while (running && socket != null && !socket.isClosed()) {
            DatagramPacket dp = new DatagramPacket(buffer, buffer.length);
            try {
                socket.receive(dp);
            } catch (IOException e) {
                if (running) {
                    DikenEngine.errorLog("UDP receive error: " + e.getMessage());
                }
                if (socket == null || socket.isClosed()) break;
                continue;
            }

            int len = dp.getLength();
            if (len <= 0) continue;

            try (ByteArrayInputStream bis = new ByteArrayInputStream(buffer, 0, len);
                 DataInputStream in = new DataInputStream(bis)) {
                NetworkPacket packet = new NetworkPacket();
                packet.read(in);
                if (listener != null) {
                    listener.onPacketReceived(packet, dp.getAddress(), dp.getPort());
                }
            } catch (IOException | RuntimeException e) {
                DikenEngine.errorLog("UDP packet parse error: " + e.getMessage());
            }
        }
    }

    public int getLocalPort() {
        return socket != null ? socket.getLocalPort() : -1;
    }

    public static InetAddress resolve(String host) {
        try {
            return InetAddress.getByName(host);
        } catch (UnknownHostException e) {
            DikenEngine.errorLog("Unknown host: " + host);
            return null;
        }
    }
}
