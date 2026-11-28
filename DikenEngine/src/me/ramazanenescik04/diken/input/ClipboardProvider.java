package me.ramazanenescik04.diken.input;

/** Clipboard bridge implemented by the active platform. */
public interface ClipboardProvider {
	String readText();
	void writeText(String text);
}
