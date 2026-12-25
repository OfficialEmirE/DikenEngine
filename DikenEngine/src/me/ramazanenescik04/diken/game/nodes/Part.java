package me.ramazanenescik04.diken.game.nodes;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

import me.ramazanenescik04.diken.game.Instance;
import me.ramazanenescik04.diken.game.io.Tag.Compound;
import me.ramazanenescik04.diken.game.setting.EnumSettingType;
import me.ramazanenescik04.diken.game.setting.Setting;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.gui.hitbox.Hitbox;
import me.ramazanenescik04.diken.renderer.FrameBitmapPool;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.ResourceLocator;

/**
 * Represents the `Part` type within the DikenEngine `game.nodes` package.
 */
public class Part extends Instance {
	private Surface surface = Surface.Stud;
	private boolean drawOutside = true;
	
	public enum Surface {
		Stud(0, 0),
		InStud(1, 0),
		Smooth(2, 0),
		Universal(-1, -1),
		Weld(3, 0),
		Motor(4, 0);
		
		public final int x, y;
		
		Surface(int x, int y) {
			this.x = x; this.y = y;
		}
	}
	
	public Part() {
		super();
		this.name = "Part";
		this.aabb = new Hitbox(0, 0, 16, 16);
		this.setAnchored(true);
	}

	public Part(int x, int y, int width, int height) {
		super("Part", x, y);
		this.aabb = new Hitbox(0, 0, width, height);
		this.setAnchored(true);
	}
	
	public Part(int x, int y) {
		super("Part", x, y);
		this.aabb = new Hitbox(0, 0, 16, 16);
		this.setAnchored(true);
	}
	
	public Bitmap render() {
		return render(null);
	}

	@Override
	public Bitmap render(Hitbox viewport) {
		int width = this.aabb.getWidth();
		int height = this.aabb.getHeight();
	
		if (width <= 0 || height <= 0)
			return null;
		var bitmap = FrameBitmapPool.newBitmap(width, height);
		int clipX = 0, clipY = 0, clipWidth = width, clipHeight = height;
		if (viewport != null) {
			clipX = Math.max(0, viewport.getX() - getRenderX());
			clipY = Math.max(0, viewport.getY() - getRenderY());
			int clipRight = Math.min(width, viewport.getX() + viewport.getWidth() - getRenderX());
			int clipBottom = Math.min(height, viewport.getY() + viewport.getHeight() - getRenderY());
			clipWidth = Math.max(0, clipRight - clipX);
			clipHeight = Math.max(0, clipBottom - clipY);
			bitmap.pushClip(clipX, clipY, clipWidth, clipHeight);
		}
		var surfaceAtlas = (ArrayBitmap) ResourceLocator.getResource("surface");
		
		if (surface == Surface.Universal) {
		    // 1. Kullanılacak iki farklı dokuyu önden bir kez çekiyoruz (Döngü içinde sürekli getResource çağırmak performansı düşürür)
		    var texture0 = surfaceAtlas.getBitmap(0, 0);
		    var texture1 = surfaceAtlas.getBitmap(1, 0);
		    
		    int texW = texture0.w; // Genellikle 16 piksel
		    int texH = texture0.h; // Genellikle 16 piksel

		    // 2. Ekranı veya hedef bitmap'i kaplayacak kadar döngü oluşturuyoruz
			int firstTileX = clipX / texW;
			int firstTileY = clipY / texH;
			int lastTileX = clipWidth == 0 ? firstTileX - 1 : (clipX + clipWidth - 1) / texW;
			int lastTileY = clipHeight == 0 ? firstTileY - 1 : (clipY + clipHeight - 1) / texH;
		    for (int y = firstTileY; y <= lastTileY; y++) {
	        for (int x = firstTileX; x <= lastTileX; x++) {
		            
		            // Satır ve sütun toplamına göre 0 veya 1 seçerek damalı/ızgara deseni oluşturuyoruz
		            var surfaceTexture = ((x + y) % 2 == 0) ? texture0 : texture1;
		            
		            // Dokuyu doğru x ve y piksel koordinatlarına çiziyoruz
		            bitmap.draw(surfaceTexture, x * texW, y * texH);
		        }
		    }
		} else {
			var surfaceTexture = surfaceAtlas.getBitmap(surface.x, surface.y);
			
			int firstTileX = clipX / surfaceTexture.w;
			int firstTileY = clipY / surfaceTexture.h;
			int lastTileX = clipWidth == 0 ? firstTileX - 1 : (clipX + clipWidth - 1) / surfaceTexture.w;
			int lastTileY = clipHeight == 0 ? firstTileY - 1 : (clipY + clipHeight - 1) / surfaceTexture.h;
			for (int y = firstTileY; y <= lastTileY; y++) {
				for (int x = firstTileX; x <= lastTileX; x++) {
					bitmap.draw(surfaceTexture, x * surfaceTexture.w, y * surfaceTexture.h);
				}
			}
		}
		
		if (drawOutside) {
			bitmap.box(-1, -1, width - 1, height - 1, 0xffababab);
			bitmap.box(0, 0, width, height, 0xffffffff);
			
		}
		if (viewport != null) {
			bitmap.popClip();
		}
		
		return bitmap;
	}

	@Override
	protected boolean isViewportAwareRender() {
		return getRotation() % 360 == 0;
	}
	
	public Surface getSurface() {
		return surface;
	}

	public void setSurface(Surface surface) {
		this.surface = surface;
	}

	public boolean isDrawOutside() {
		return drawOutside;
	}

	public void setDrawOutside(boolean drawOutside) {
		this.drawOutside = drawOutside;
	}

	@Override
	public List<SettingCategory> getNodeSettings() {
		var key = new SettingCategory.SettingKey(Part.class, "Part", ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(0, 1));
		
		String[] typeOptions = new String[Surface.values().length];
        for (int i = 0; i < typeOptions.length; i++) {
            typeOptions[i] = Surface.values()[i].name();
        }
		
		var settingCategory = SettingCategory
				.createSettingCategory(key)
				.addSetting(new Setting<>("Surface", surface.name(), typeOptions, String.class, EnumSettingType.LIST_SELECT)
						.addChangeListener(value -> this.setSurface(Surface.valueOf(value))))
				.addSetting(new Setting<>("DrawOutside", this.drawOutside, Boolean.class, EnumSettingType.CHECK_BOX)
						.addChangeListener(this::setDrawOutside));
		
		var list = super.getNodeSettings();
		list.add(settingCategory);
		return list;
	}

	@Override
	public void saveNodeData(Compound tag) {
		super.saveNodeData(tag);
		tag.putBoolean("drawOutside", drawOutside);
	}

	@Override
	public void loadNodeData(Compound tag) {
		super.loadNodeData(tag);
		this.drawOutside = tag.getBoolean("drawOutside", true);
	}

	@Override
	public void saveNodeData(DataOutputStream out) throws IOException {
		super.saveNodeData(out);
		out.writeUTF(surface.name());
	}

	@Override
	public void loadNodeData(DataInputStream in) throws IOException {
		super.loadNodeData(in);
		this.surface = Surface.valueOf(in.readUTF());
	}
}

