package me.ramazanenescik04.diken.gui;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import me.ramazanenescik04.diken.resource.Bitmap;

/** Converts desktop AWT fonts into the platform-neutral bitmap font model. */
public final class AwtFontFactory {
	private AwtFontFactory() {}

	public static UniFont fromAwtFont(Font awtFont, boolean registerFont) {
		UniFont font = new UniFont();
		Locale locale = Locale.getDefault();
		font.name = "%s.%d".formatted(awtFont.getFontName(), awtFont.getSize()).replace(" ", "_");
		font.displayName = "%s_%s-%s".formatted(awtFont.getFontName(), locale.getLanguage(), locale.getCountry());

		BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = scratch.createGraphics();
		graphics.setFont(awtFont);
		FontMetrics metrics = graphics.getFontMetrics();
		graphics.dispose();

		Map<Character, Bitmap> bitmaps = new ConcurrentHashMap<>();
		for (int codePoint = 0; codePoint < awtFont.getNumGlyphs(); codePoint++) {
			if (!awtFont.canDisplay(codePoint)) continue;
			int width = metrics.charWidth(codePoint) + 1;
			int height = metrics.getHeight();
			if (width <= 0 || height <= 0) continue;
			char character = (char) codePoint;
			bitmaps.put(character, renderChar(character, awtFont, metrics, width, height));
		}
		font.charBitmaps.putAll(bitmaps);
		if (registerFont) UniFont.register(font);
		return font;
	}

	private static Bitmap renderChar(char character, Font font, FontMetrics metrics, int width, int height) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setFont(font);
		graphics.setColor(Color.WHITE);
		graphics.drawString(String.valueOf(character), 0, metrics.getAscent());
		graphics.dispose();
		int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
		return new Bitmap(width, height, pixels);
	}
}
