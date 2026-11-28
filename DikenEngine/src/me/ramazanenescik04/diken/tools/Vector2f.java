package me.ramazanenescik04.diken.tools;

import java.io.Serializable;

/** Platform-independent float vector used for coordinate conversions. */
public final class Vector2f implements Serializable {
	private static final long serialVersionUID = 1L;

	public float x;
	public float y;

	public Vector2f(float x, float y) {
		this.x = x;
		this.y = y;
	}
}
