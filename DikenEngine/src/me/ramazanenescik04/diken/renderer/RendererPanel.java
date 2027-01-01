package me.ramazanenescik04.diken.renderer;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

import me.ramazanenescik04.diken.resource.Bitmap;

/**
 * Software renderer'ın framebuffer'ını gösteren Swing paneli.
 * İki BufferedImage arasında takas yapar (kopya yok): renderer arka buffer'a çizer,
 * present() çağrısında ön/arka yer değiştirir, paint ön buffer'ı gösterir.
 */
public class RendererPanel extends Canvas {
	private static final long serialVersionUID = -4127449942800588594L;

	private final Object frameLock = new Object();

	private BufferedImage frontImage;
	private BufferedImage backImage;
	private Bitmap frontBitmap;
	private Bitmap backBitmap;

	private long frameVersion;
	private long lastPaintedFrameVersion;
	private long fpsWindowStart = System.currentTimeMillis();
	private int framesInWindow;
	private volatile int presentedFPS;

	public RendererPanel(int width, int height) {
		int w = Math.max(1, width);
		int h = Math.max(1, height);
		setPreferredSize(new Dimension(w, h));
		setBackground(Color.BLACK);
		setFocusable(true);
		allocateBuffers(w, h);
	}

	/** Renderer'ın bu karede çizeceği arka buffer. Her karede yeniden çağır. */
	public Bitmap acquireFrameBuffer(int logicalWidth, int logicalHeight) {
		synchronized (frameLock) {
			int w = Math.max(1, logicalWidth);
			int h = Math.max(1, logicalHeight);
			if (backBitmap.w != w || backBitmap.h != h) {
				allocateBuffers(w, h);
			}
			return backBitmap;
		}
	}

	/** Çizilen arka buffer'ı öne alır ve ekranı yeniler. */
	public void present() {
		synchronized (frameLock) {			
			BufferedImage tmpImage = frontImage;
			frontImage = backImage;
			backImage = tmpImage;

			Bitmap tmpBitmap = frontBitmap;
			frontBitmap = backBitmap;
			backBitmap = tmpBitmap;

			frameVersion++;
		}
		swap();
	}

	/** Eski çağrıları kırmamak için; scale artık kullanılmıyor. */
	@Deprecated
	public void present(int scale) {
		present();
	}

	public int getPresentedFPS() {
		return presentedFPS;
	}

	/** En son sunulan karenin kopyası. */
	public Bitmap getFrameSnapshot() {
		synchronized (frameLock) {
			return frontBitmap.clone();
		}
	}

	private void allocateBuffers(int w, int h) {
		frontImage = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		backImage = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		frontBitmap = wrapImage(frontImage, w, h);
		backBitmap = wrapImage(backImage, w, h);
	}

	/** Bitmap, BufferedImage'ın piksel dizisini paylaşır: ayrıca kopya gerekmez. */
	private static Bitmap wrapImage(BufferedImage image, int w, int h) {
		int[] data = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
		return Bitmap.wrap(w, h, data);
	}
	
	private void swap() {
		var bufferStrategy = this.getBufferStrategy();
		if (bufferStrategy == null) {
			this.createBufferStrategy(3);
			return;
		}
		
		Graphics g = bufferStrategy.getDrawGraphics();
		
		synchronized (frameLock) {
			int w = getWidth();
			int h = getHeight();
			if (frontImage.getWidth() == w && frontImage.getHeight() == h) {
				g.drawImage(frontImage, 0, 0, null);
			} else {
				g.drawImage(frontImage, 0, 0, w, h, null);
			}

			if (frameVersion != lastPaintedFrameVersion) {
				lastPaintedFrameVersion = frameVersion;
				framesInWindow++;
				long now = System.currentTimeMillis();
				if (now - fpsWindowStart >= 1000) {
					presentedFPS = framesInWindow;
					framesInWindow = 0;
					fpsWindowStart = now;
				}
			}
		}
		g.dispose();
		
		bufferStrategy.show();
	}
}