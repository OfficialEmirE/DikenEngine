package me.ramazanenescik04.diken.game.network;

import me.ramazanenescik04.diken.game.Instance;
import me.ramazanenescik04.diken.game.Node;

/**
 * Bir Instance'ın dönüş (position/rotation) bilgisini ağ üzerinden
 * senkronize eden component. NetworkManager tarafından kullanılır.
 */
public class NetworkTransform extends Node {

    public int x;
    public int y;
    public float rotation;

    public NetworkTransform() {
        this.name = "NetworkTransform";
        this.setArchivable(false);
    }

    public NetworkTransform(int x, int y, float rotation) {
        this.x = x;
        this.y = y;
        this.rotation = rotation;
        this.name = "NetworkTransform";
        this.setArchivable(false);
    }

    public void syncFrom(Instance instance) {
        this.x = instance.getX();
        this.y = instance.getY();
        this.rotation = instance.getRotation();
    }

    public void applyTo(Instance instance) {
        instance.setX(x);
        instance.setY(y);
        instance.setRotation(rotation);
    }

    public int getX() {
        return x;
    }

    public void setX(int x) {
        this.x = x;
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        this.y = y;
    }

    public float getRotation() {
        return rotation;
    }

    public void setRotation(float rotation) {
        this.rotation = rotation;
    }
}