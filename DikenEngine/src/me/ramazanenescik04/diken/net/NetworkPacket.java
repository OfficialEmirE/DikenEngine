package me.ramazanenescik04.diken.net;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.UUID;

/**
 * Ağ üzerinden gönderilen/alınan temel paket. DikenEngine'in mevcut
 * DataInputStream/DataOutputStream tabanlı IO kalıbına uygun olarak
 * tasarlanmıştır.
 */
public class NetworkPacket {

    public PacketType type;
    public UUID senderId;        // Gönderen istemci/sunucu ağ kimliği
    public UUID targetNetId;     // Hedef node (null ise hepsi / yayın)
    public long timestamp;       // Gönderim zamanı (nanoTime tabanlı)
    public byte[] payload;       // İçerik (alt sınıflar özelleştirebilir)

    public NetworkPacket() {
        this.type = PacketType.PING;
        this.senderId = null;
        this.targetNetId = null;
        this.timestamp = System.nanoTime();
        this.payload = new byte[0];
    }

    public NetworkPacket(PacketType type, UUID senderId, UUID targetNetId, byte[] payload) {
        this.type = type;
        this.senderId = senderId;
        this.targetNetId = targetNetId;
        this.timestamp = System.nanoTime();
        this.payload = payload != null ? payload : new byte[0];
    }

    /**
     * Paketi binary bir DataOutputStream'e yazar.
     */
    public void write(DataOutputStream out) throws IOException {
        out.writeUTF(type.name());
        out.writeUTF(senderId != null ? senderId.toString() : "");
        out.writeUTF(targetNetId != null ? targetNetId.toString() : "");
        out.writeLong(timestamp);
        out.writeInt(payload.length);
        if (payload.length > 0) {
            out.write(payload);
        }
    }

    /**
     * Bir DataInputStream'den paketi okur.
     */
    public void read(DataInputStream in) throws IOException {
        this.type = PacketType.valueOf(in.readUTF());
        String sid = in.readUTF();
        this.senderId = sid.isEmpty() ? null : UUID.fromString(sid);
        String tid = in.readUTF();
        this.targetNetId = tid.isEmpty() ? null : UUID.fromString(tid);
        this.timestamp = in.readLong();
        int len = in.readInt();
        if (len < 0 || len > in.available()) {
            throw new IOException("Invalid network payload length: " + len);
        }
        this.payload = new byte[len];
        if (len > 0) {
            in.readFully(payload);
        }
    }

    @Override
    public String toString() {
        return "NetworkPacket[type=" + type + ", sender=" + senderId + ", target=" + targetNetId + ", len=" + payload.length + "]";
    }
}
