package me.ramazanenescik04.diken.net;

/**
 * Ağ paketi türleri. DikenEngine multiplayer protokolünde kullanılır.
 */
public enum PacketType {
    // Bağlantı
    JOIN_REQUEST,   // İstemci sunucuya katılmak ister
    JOIN_ACCEPT,    // Sunucu istemciyi kabul eder, ağ kimliği verir
    JOIN_REJECT,    // Sunucu reddeder
    LEAVE,          // İstemci ayrılır / sunucu atar

    // Senkronizasyon
    SYNC_TRANSFORM, // Instance konum/ dönüş bilgisi
    SYNC_PROPERTY,  // Genel node özelliği (ör. health, can)
    SPAWN_NODE,     // Yeni networked node oluştur
    DESTROY_NODE,   // Networked node yok et

    // RPC / Komut
    RPC_CALL,       // Uzaktaki bir node üzerinden metod çağrısı
    CHAT_MESSAGE,   // Sohbet mesajı
    PING,           // Gecikme testi
    PONG,
}