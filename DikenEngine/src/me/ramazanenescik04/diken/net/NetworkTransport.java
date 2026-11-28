package me.ramazanenescik04.diken.net;

import java.net.InetAddress;

/**
 * Ağ taşıma soyutlaması. UDP (ve ileride TCP) farklı implementations için
 * ortak bir arayüz sağlar.
 */
public interface NetworkTransport {

    void open() throws java.net.SocketException;

    void close();

    boolean isOpen();

    /**
     * Belirli bir adrese paket gönderir.
     */
    void send(NetworkPacket packet, InetAddress address, int remotePort);

    /**
     * Adres gerektirmeyen (ör. broadcast) gönderim. Varsayılan olarak
     * işlem görmez;-alt sınıflar override edebilir.
     */
    default void send(NetworkPacket packet) {
        // Varsayılan: adresli send kullanın.
    }
}