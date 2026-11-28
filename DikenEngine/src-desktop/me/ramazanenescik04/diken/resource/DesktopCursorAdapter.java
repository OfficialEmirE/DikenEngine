package me.ramazanenescik04.diken.resource;

import java.awt.Cursor;
import java.awt.Point;
import java.awt.Toolkit;
import java.util.Map;
import java.util.WeakHashMap;

public final class DesktopCursorAdapter {
	private static final Map<CursorResource, Cursor> CACHE = new WeakHashMap<>();

	private DesktopCursorAdapter() {}

	public static synchronized Cursor getCursor(CursorResource resource) {
		return CACHE.computeIfAbsent(resource, key -> {
			Bitmap bitmap = key.cursorBitmap == null ? IOResource.missingTexture : key.cursorBitmap;
			return Toolkit.getDefaultToolkit().createCustomCursor(
				me.ramazanenescik04.diken.resource.DesktopImageUtils.toImage(bitmap),
				new Point(0, 0), "cursor-" + System.nanoTime());
		});
	}
}
