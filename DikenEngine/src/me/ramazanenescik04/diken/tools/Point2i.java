package me.ramazanenescik04.diken.tools;

import java.io.Serializable;

/** Platform-independent integer point used by the engine model. */
public final class Point2i implements Serializable {
	private static final long serialVersionUID = 1L;

	public int x;
	public int y;

	public Point2i() {
		this(0, 0);
	}

	public Point2i(int x, int y) {
		this.x = x;
		this.y = y;
	}

	public void setLocation(int x, int y) {
		this.x = x;
		this.y = y;
	}

	@Override
	public boolean equals(Object obj) {
		return obj instanceof Point2i point && point.x == x && point.y == y;
	}

	@Override
	public int hashCode() {
		return 31 * x + y;
	}

	@Override
	public String toString() {
		return "Point2i[" + x + ", " + y + "]";
	}
}
