package me.ramazanenescik04.diken;

import java.util.ArrayList;
import java.util.List;

import me.ramazanenescik04.diken.game.World;
import me.ramazanenescik04.diken.input.InputDevice;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.CursorResource;
import me.ramazanenescik04.diken.gui.UniFont;
import me.ramazanenescik04.diken.log.ConsoleLog;
import me.ramazanenescik04.diken.log.ConsoleLog.LogType;
import me.ramazanenescik04.diken.tools.Utils;

/** Shared engine API for non-desktop targets. Platform launch code lives in src-web. */
public class DikenEngine {
	public static final String VERSION = "4.0.0";
	public static final int protocolVersion = 400;

	private static DikenEngine instance;
	public int currentFPS = -1;
	public UniFont defaultFont;
	public InputDevice input;
	public CursorResource cursorResource;
	public final Config config = new Config();
	private World world;
	private int width = 800;
	private int height = 600;
	private int scale = 1;
	private boolean studioMode;
	private final List<IEngineListener> listeners = new ArrayList<>();

	public DikenEngine() {
		instance = this;
	}

	public static DikenEngine getEngine() { return instance; }
	public static boolean isInitialized() { return instance != null; }
	public static void log(LogType type, String message) { ConsoleLog.sendLog(type, message); }
	public static void log(String message) { log(LogType.C_LOG, message); }
	public static void errorLog(String message) { log(LogType.C_ERR, message); }
	public static void errorLog(String message, Throwable error) { errorLog(message + "\n" + Utils.getStackTraceString(error)); }

	public void setWorld(World world) {
		World previous = this.world;
		this.world = world;
		if (world != null) world.engine = this;
		listeners.forEach(listener -> listener.worldChanged(previous, world));
	}
	public World getWorld() { return world; }
	public void setCursor(CursorResource cursor) { cursorResource = cursor; }
	public int getScaledWidth() { return Math.max(1, width / Math.max(1, scale)); }
	public int getScaledHeight() { return Math.max(1, height / Math.max(1, scale)); }
	public int getScale() { return scale; }
	public boolean isStudioMode() { return studioMode; }
	public void render(Bitmap bitmap) { if (world != null) world.render(bitmap); }
	public void addEngineListener(IEngineListener listener) { listeners.add(listener); }
	public void removeEngineListener(IEngineListener listener) { listeners.remove(listener); }
}
