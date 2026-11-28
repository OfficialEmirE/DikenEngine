package me.ramazanenescik04.diken.tools;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;

import javax.swing.JFrame;

/** Desktop-only helpers for browser launching and temporary dialog owners. */
public final class DesktopUtils {
	private DesktopUtils() {}

	public static void openPage(URI uri) {
		if (!Desktop.isDesktopSupported()) return;
		try {
			Desktop.getDesktop().browse(uri);
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	public static JFrame getInvisibleFrame() {
		JFrame frame = new JFrame();
		frame.setUndecorated(true);
		frame.setSize(0, 0);
		frame.setLocationRelativeTo(null);
		frame.setFocusable(false);
		frame.setVisible(true);
		return frame;
	}
}
