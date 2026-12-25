package me.ramazanenescik04.diken.game.nodes;

import java.awt.Point;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.Instance;
import me.ramazanenescik04.diken.game.World;
import me.ramazanenescik04.diken.game.setting.EnumSettingType;
import me.ramazanenescik04.diken.game.setting.Setting;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.EnumResource;
import me.ramazanenescik04.diken.resource.ResourceLocator;

/**
 * Represents the `Sky` type within the DikenEngine `game.nodes` package.
 */
public class Sky extends Instance {
	private transient Bitmap skyBitmap;
	private transient int width = 1, height = 1;
	private transient Bitmap cachedRender;
	private transient Bitmap cachedSkyBitmap;
	private transient String cachedResourceID;
	private transient int cachedWidth = -1, cachedHeight = -1, cachedColor;
	
	public String resourceID = "empty";
	private Point offset = new Point(-10, -10);
	private static final double CAMERA_PARALLAX = 0.05;
	private boolean resourceLoaded = false;

	public Sky() {
		super("Sky");
	}
	
	public Sky(int color) {
		super("Sky");
		this.setColor(color);
	}
	
	public Sky(String skyBitmap) {
		super("Sky");
		this.resourceID = skyBitmap;
	}
	
	public String getTexture() {
		return resourceID;
	}
	
	public void setTexture(String resourceID) {
		this.resourceID = resourceID;
		this.reloadNode();
	}

	@Override
	public Bitmap render() {
		if (width < 1) {
			this.width = 1;
		}
		
		if (height < 1) {
			this.height = 1;
		}
		
		int color = this.getColor();
		if (cachedRender != null
				&& cachedWidth == width
				&& cachedHeight == height
				&& cachedColor == color
				&& cachedSkyBitmap == skyBitmap
				&& java.util.Objects.equals(cachedResourceID, resourceID)) {
			return cachedRender;
		}

		Bitmap bitmap = new Bitmap(width, height);
		bitmap.clear(color);
		if (this.skyBitmap != null) {
			int phaseX = Math.floorMod(offset.x + 10, skyBitmap.w);
			int phaseY = Math.floorMod(offset.y + 10, skyBitmap.h);
			int startX = phaseX == 0 ? 0 : phaseX - skyBitmap.w;
			int startY = phaseY == 0 ? 0 : phaseY - skyBitmap.h;
			for (int y = startY; y < bitmap.h; y += skyBitmap.h) {
				for (int x = startX; x < bitmap.w; x += skyBitmap.w) {
					bitmap.blendDraw(skyBitmap, x, y, color);
				}
			}
		}
		cachedRender = bitmap;
		cachedSkyBitmap = skyBitmap;
		cachedResourceID = resourceID;
		cachedWidth = width;
		cachedHeight = height;
		cachedColor = color;
		return cachedRender;
	}

	@Override
	public void update(World world, DikenEngine engine) {
		syncToCamera(world, engine);
		
		super.update(world, engine);
		
		if (!resourceLoaded ) {
			skyBitmap = world.getResource(resourceID, EnumResource.IMAGE);
			resourceLoaded = true;
			invalidateRenderCache();
		}
	}

	public void syncToCamera(World world, DikenEngine engine) {
		float activeZoom = Math.max(0.1f, world.getCamera().getZoom());
        int sceneWidth = Math.max(1, Math.round(engine.getScaledWidth() / activeZoom));
        int sceneHeight = Math.max(1, Math.round(engine.getScaledHeight() / activeZoom));
		int parallaxX = Math.round(world.getCamera().getX() * (float) CAMERA_PARALLAX);
		int parallaxY = Math.round(world.getCamera().getY() * (float) CAMERA_PARALLAX);
		int offsetX = -10 - parallaxX;
		int offsetY = -10 - parallaxY;
		if (offset.x != offsetX || offset.y != offsetY) {
			offset.setLocation(offsetX, offsetY);
			invalidateRenderCache();
		}
		int nextWidth = sceneWidth + 20;
		int nextHeight = sceneHeight + 20;
		if (width != nextWidth || height != nextHeight) {
			width = nextWidth;
			height = nextHeight;
			invalidateRenderCache();
		}
	}

	@Override
	public int getRenderX() {
		return -10;
	}
	
	@Override
	public int getRenderY() {
		return -10;
	}
	
	@Override
	protected boolean isCameraIndependent() {
		return true;
	}

	@Override
	protected void reloadNode() {
		this.resourceLoaded = false;
		invalidateRenderCache();
	}

	private void invalidateRenderCache() {
		cachedRender = null;
		cachedSkyBitmap = null;
		cachedResourceID = null;
		cachedWidth = -1;
		cachedHeight = -1;
		invalidateCachedRender();
	}

	@Override
	public List<SettingCategory> getNodeSettings() {
		var key = new SettingCategory.SettingKey(Sky.class, "Sky", ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(3, 1));
		
		var settingCategory = SettingCategory
				.createSettingCategory(key)
				.addSetting(new Setting<String>("Texture ID", resourceID, String.class, EnumSettingType.RESOURCE_SELECT).addChangeListener(this::setTexture));
		
		var list = super.getNodeSettings();
		list.add(settingCategory);
		return list;
	}

	@Override
	public void saveNodeData(DataOutputStream out) throws IOException {
		super.saveNodeData(out);
		out.writeUTF(resourceID);
	}

	@Override
	public void loadNodeData(DataInputStream in) throws IOException {
		super.loadNodeData(in);
		this.resourceID = in.readUTF();
		this.resourceLoaded = false;
	}
}
