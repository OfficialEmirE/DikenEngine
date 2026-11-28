package me.ramazanenescik04.diken.input;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;

public final class DesktopClipboardProvider implements ClipboardProvider {
	@Override
	public String readText() {
		try {
			Object contents = Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
			return contents == null ? null : contents.toString();
		} catch (Exception e) {
			return null;
		}
	}

	@Override
	public void writeText(String text) {
		try {
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
		} catch (Exception ignored) {
		}
	}
}
