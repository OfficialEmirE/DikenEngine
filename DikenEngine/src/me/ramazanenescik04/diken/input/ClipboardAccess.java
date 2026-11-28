package me.ramazanenescik04.diken.input;

/** Optional clipboard access for text fields. */
public final class ClipboardAccess {
	private static volatile ClipboardProvider provider;

	private ClipboardAccess() {}

	public static void installProvider(ClipboardProvider provider) {
		ClipboardAccess.provider = provider;
	}

	public static String readText() {
		ClipboardProvider current = provider;
		return current == null ? null : current.readText();
	}

	public static void writeText(String text) {
		ClipboardProvider current = provider;
		if (current != null) current.writeText(text);
	}
}
