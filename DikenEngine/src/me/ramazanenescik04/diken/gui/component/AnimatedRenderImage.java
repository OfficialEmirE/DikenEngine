package me.ramazanenescik04.diken.gui.component;

import java.util.List;

import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.Animation;
import me.ramazanenescik04.diken.game.NodeResource;
import me.ramazanenescik04.diken.game.World;
import me.ramazanenescik04.diken.game.io.Tag.Compound;
import me.ramazanenescik04.diken.game.nodes.ImageType;
import me.ramazanenescik04.diken.game.setting.EnumSettingType;
import me.ramazanenescik04.diken.game.setting.Setting;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.gui.UDim2;
import me.ramazanenescik04.diken.gui.hitbox.IHitbox;
import me.ramazanenescik04.diken.renderer.FrameBitmapPool;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.EnumResource;
import me.ramazanenescik04.diken.resource.ResourceLocator;

/**
 * Represents the `RenderImage` type within the DikenEngine `gui.compoment` package.
 */
public class AnimatedRenderImage extends GuiComponent {
	protected NodeResource<Animation> resource = new NodeResource<>("empty", EnumResource.ANIMATION);
	
	private ImageType imageType = ImageType.Texture;
	private boolean xFlip = false;
	private boolean playing = false;
	private int color = 0xffffffff;

	public AnimatedRenderImage() {
		this("empty", UDim2.zero, UDim2.defaultV);
	}

	public AnimatedRenderImage(String btpID, UDim2 position, UDim2 size) {
		super(position, size);
		this.setName("Animated-RenderImage");
		
		setTexture(btpID);
	}
	
	public String getTexture() {
		return resource.getKey();
	}

	public void setTexture(String texture) {
		resource.setKey(texture);
	}
	
	public ImageType getImageType() {
		return imageType;
	}

	public void setImageType(ImageType imageType) {
		this.imageType = imageType;
	}
	
	public boolean isPlaying() {
		return playing;
	}

	public void setPlaying(boolean playing) {
		this.playing = playing;
	}

	public boolean isxFlip() {
		return xFlip;
	}

	public void setxFlip(boolean xFlip) {
		this.xFlip = xFlip;
	}
	
	public int getColor() {
		return color;
	}

	public void setColor(int color) {
		this.color = color;
	}

	public Bitmap render() {
		var resource = this.resource.getResource();
		IHitbox size = this.getLocalAbsoluteBounds();
		
		if (resource == null)
			return null;
		
		var texture = resource.getCurrentFrame();
		
		if (texture == null)
			return null;
		
		if (xFlip)
			texture = texture.opposite(false);
		
		if (this.imageType == ImageType.Texture) {
			Bitmap thisBitmap = FrameBitmapPool.newBitmap(size.getWidth(), size.getHeight());
			for (var y = 0; y < (size.getHeight() / texture.h) + 1; y++) {
				for (var x = 0; x < (size.getWidth() / texture.w) + 1; x++) {
					thisBitmap.blendDraw(texture, x * texture.w, y * texture.h, this.getColor());
				}
			}
			return thisBitmap;
		} else if (this.imageType == ImageType.Decal) {
			Bitmap scaledTexture = FrameBitmapPool.newBitmap(size.getWidth(), size.getHeight());
			texture.scaleInto(scaledTexture);
			scaledTexture.multiplyBlendColor(this.getColor());
			return scaledTexture;
		}
		
		return null;
	}
	
	@Override
	public void update(World world, DikenEngine engine) {
		super.update(world, engine);
		
		resource.update(world);
		
		if (playing && this.resource.isLoaded()) {
			this.resource.getResource().update(System.currentTimeMillis());
		}
	}

	@Override
	protected void reloadNode() {
		resource.reloadResource();
	}
	
	@Override
	public List<SettingCategory> getNodeSettings() {
		var key = new SettingCategory.SettingKey(AnimatedRenderImage.class, "AnimatedRenderImage", ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(12, 2));
		
		var settingCategory = SettingCategory
				.createSettingCategory(key)
				.addSetting(new Setting<String>("Texture", this.resource.getKey(), String.class, EnumSettingType.RESOURCE_SELECT).addChangeListener(this::setTexture))
				.addSetting(new Setting<>("ImageType", this.imageType, ImageType.values(), ImageType.class, EnumSettingType.LIST_SELECT)
						.addChangeListener(this::setImageType))
				.addSetting(new Setting<>("Playing", playing, Boolean.class, EnumSettingType.CHECK_BOX).addChangeListener(this::setPlaying))
				.addSetting(new Setting<>("XFlip", this.xFlip, Boolean.class, EnumSettingType.CHECK_BOX).addChangeListener(this::setxFlip))
				.addSetting(new Setting<>("Color", this.color, Integer.class, EnumSettingType.COLOR_PICKER).addChangeListener(this::setColor));
		
		var list = super.getNodeSettings();
		list.add(settingCategory);
		return list;
	}

	@Override
	public void saveNodeData(Compound tag) {
		super.saveNodeData(tag);
		tag.putBoolean("xFlip", xFlip);
		tag.putBoolean("playing", playing);
		tag.putString("imageType", imageType.name());
		tag.putString("resourceKey", resource.getKey());
		tag.putInt("color", color);
	}

	@Override
	public void loadNodeData(Compound tag) {
		super.loadNodeData(tag);
		this.xFlip = tag.getBoolean("xFlip", false);
		this.playing = tag.getBoolean("playing", false);
		this.imageType = ImageType.valueOf(tag.getString("imageType", "Texture"));
		this.resource.setKey(tag.getString("resourceKey", "empty"));
		this.color = tag.getInt("color", color);
	}
}
