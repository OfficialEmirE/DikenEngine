package me.ramazanenescik04.diken.renderer;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

import javax.swing.JPanel;

import me.ramazanenescik04.diken.resource.Bitmap;

/** Swing presentation surface for the engine's software-rendered framebuffer. */
public class RendererPanel extends JPanel {
	private static final long serialVersionUID = -4127449942800588594L;

	private final Object frameLock = new Object();
	private Bitmap frameBitmap = new Bitmap(1, 1);
	private BufferedImage presentedImage = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
	private int logicalWidth = 1;
	private int logicalHeight = 1;
	private int renderScale = 1;
	private long frameVersion;
	private long lastPaintedFrameVersion;
	private long paintFpsWindowStart = System.currentTimeMillis();
	private int paintedFramesInWindow;
	private volatile int presentedFPS;

	public RendererPanel(int width, int height) {
		setPreferredSize(new Dimension(Math.max(1, width), Math.max(1, height)));
		setBackground(Color.BLACK);
		setFocusable(true);
	}

	public Bitmap acquireFrameBuffer(int logicalWidth, int logicalHeight) {
		synchronized (frameLock) {
			ensureFrameBuffers(logicalWidth, logicalHeight);
			return frameBitmap;
		}
	}

	public void present(int scale) {
		synchronized (frameLock) {
			this.renderScale = Math.max(1, scale);
			copyFrameForPresentation();
			frameVersion++;
		}
		repaint();
	}

	public int getPresentedFPS() {
		return presentedFPS;
	}

	public Bitmap getFrameSnapshot() {
		synchronized (frameLock) {
			return frameBitmap.clone();
		}
	}

	private void ensureFrameBuffers(int requestedWidth, int requestedHeight) {
		int safeWidth = Math.max(1, requestedWidth);
		int safeHeight = Math.max(1, requestedHeight);
		logicalWidth = safeWidth;
		logicalHeight = safeHeight;
		if (frameBitmap.w != safeWidth || frameBitmap.h != safeHeight) {
			frameBitmap = new Bitmap(safeWidth, safeHeight);
			presentedImage = new BufferedImage(safeWidth, safeHeight, BufferedImage.TYPE_INT_ARGB);
		}
	}

	private void copyFrameForPresentation() {
		int[] source = frameBitmap.pixels.array();
		int[] target = ((DataBufferInt) presentedImage.getRaster().getDataBuffer()).getData();
		System.arraycopy(source, 0, target, 0, Math.min(logicalWidth * logicalHeight, Math.min(source.length, target.length)));
	}

	@Override
	protected void paintComponent(Graphics graphics) {
		super.paintComponent(graphics);
		synchronized (frameLock) {
			Graphics2D g = (Graphics2D) graphics.create();
			try {
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
				g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
				int targetWidth = Math.max(1, logicalWidth * renderScale);
				int targetHeight = Math.max(1, logicalHeight * renderScale);
				if (targetWidth != getWidth() || targetHeight != getHeight()) {
					targetWidth = getWidth();
					targetHeight = getHeight();
				}
				g.drawImage(presentedImage, 0, 0, targetWidth, targetHeight, null);
				if (frameVersion != lastPaintedFrameVersion) {
					lastPaintedFrameVersion = frameVersion;
					paintedFramesInWindow++;
					long now = System.currentTimeMillis();
					if (now - paintFpsWindowStart >= 1000) {
						presentedFPS = paintedFramesInWindow;
						paintedFramesInWindow = 0;
						paintFpsWindowStart = now;
					}
				}
			} finally {
				g.dispose();
			}
		}
	}
}
