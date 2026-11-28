package me.ramazanenescik04.diken.resource;

import java.awt.image.BufferedImage;

/** Desktop bridge for converting engine pixel buffers to AWT images. */
public final class DesktopImageUtils {
	private DesktopImageUtils() {}

	public static BufferedImage toImage(Bitmap bitmap) {
		BufferedImage image = new BufferedImage(bitmap.w, bitmap.h, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, bitmap.w, bitmap.h, bitmap.pixels.array(), 0, bitmap.w);
		return image;
	}
}
