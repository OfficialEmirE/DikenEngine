package me.ramazanenescik04.diken.tools;

import java.io.Serializable;

/** Platform-independent integer dimensions. */
public record Size2i(int width, int height) implements Serializable {
	private static final long serialVersionUID = 1L;
}
