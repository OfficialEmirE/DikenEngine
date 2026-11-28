package me.ramazanenescik04.diken.game.network;

import me.ramazanenescik04.diken.game.Node;
import me.ramazanenescik04.diken.game.io.Tag;
import java.util.UUID;

/**
 * Bir Node'u ağ üzerinden çoğaltılabilir (networked) hale getiren component.
 * NetworkManager, NetworkIdentity taşıyan node'ları takip eder ve onların
 * özelliklerini diğer istemcilere senkronize eder.
 *
 * <p>Her NetworkIdentity benzersiz bir {@link #networkId} sahiptir. Bu kimlik,
 * tüm istemcilerde aynı node'u tanımlamak için kullanılır.
 */
public class NetworkIdentity extends Node {

    public UUID networkId;
    public boolean ownerOnly = false;  // true ise sadece sahibi (owner) değişiklik yapabilir
    public UUID ownerId;               // Bu node'u kontrol eden istemci kimliği

    public NetworkIdentity() {
        this.networkId = UUID.randomUUID();
        this.name = "NetworkIdentity";
        this.setArchivable(true);
    }

    public NetworkIdentity(UUID networkId) {
        this.networkId = networkId;
        this.name = "NetworkIdentity";
        this.setArchivable(true);
    }

    public UUID getNetworkId() {
        return networkId;
    }

    public void setNetworkId(UUID networkId) {
        this.networkId = networkId;
    }

    public boolean isOwnerOnly() {
        return ownerOnly;
    }

    public void setOwnerOnly(boolean ownerOnly) {
        this.ownerOnly = ownerOnly;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(UUID ownerId) {
        this.ownerId = ownerId;
    }

    public boolean isOwner(UUID clientId) {
        return ownerId != null && ownerId.equals(clientId);
    }

    @Override
    public void saveNodeData(Tag.Compound tag) {
        super.saveNodeData(tag);
        if (networkId != null) tag.putUUID("networkId", networkId);
        if (ownerId != null) tag.putUUID("ownerId", ownerId);
        tag.putBoolean("ownerOnly", ownerOnly);
    }

    @Override
    public void loadNodeData(Tag.Compound tag) {
        super.loadNodeData(tag);
        networkId = tag.getUUID("networkId", networkId != null ? networkId : UUID.randomUUID());
        ownerId = tag.getUUID("ownerId", null);
        ownerOnly = tag.getBoolean("ownerOnly", false);
    }
}
