package me.ramazanenescik04.diken.game;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import me.ramazanenescik04.diken.game.event.Event;
import me.ramazanenescik04.diken.game.io.Tag;
import me.ramazanenescik04.diken.game.setting.EnumSettingType;
import me.ramazanenescik04.diken.game.setting.Setting;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.gui.hitbox.Hitbox;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.ResourceLocator;

public abstract class Instance extends Node {
    public final Event OnCollision = new Event();
    public final Event OnPreRender = new Event();
    public final Event OnPostRender = new Event();

    private int x;
    private int y;
    
    private float scaleX = 1.0f;
    private float scaleY = 1.0f;
    private float rotation = 0.0f;
    
    protected Hitbox aabb = null;
    private int color = 0xFFFFFFFF; // Varsayılan Beyaz
    private float transparency;
    
    protected boolean solid = true;
    protected boolean anchored = false;
    private RenderType renderType = RenderType.RenderAll;
    private boolean sortByY = false;
    private transient Bitmap cachedRender;
    
    public enum RenderType {
    	InVisible,
    	OnlyRenderThis,
    	OnlyRenderChildrens,
    	RenderAll
    }

    public Instance() {
        this("Instance");
    }

    public Instance(String name) {
        super(name);
        OnPropertyChanged.Connect(_ -> {
            invalidateCachedRender();
            invalidateParentRenderCaches();
        });
		OnPropertyChangedDescendant.Connect(_ -> {
			invalidateCachedRender();
			invalidateParentRenderCaches();
		});
    }

    public Instance(String name, int x, int y) {
        super(name);
        this.x = x;
        this.y = y;
    }

    public abstract Bitmap render();

    /** Renders using the world-space camera viewport when the subclass supports clipping. */
    public Bitmap render(Hitbox viewport) {
        return render();
    }
    
    public void draw(Bitmap btp) {
        draw(btp, null);
    }

    @Override
    public void draw(Bitmap btp, Hitbox viewport) {
    	OnPreRender.FireEvent();
    	
    	if (aabb != null && aabb.getRotation() != this.rotation) {
    		this.aabb.setRotation(rotation);
    	}
    	
        if (renderType == RenderType.InVisible) return;
        
        boolean renderSelf =
                renderType == RenderType.RenderAll ||
                renderType == RenderType.OnlyRenderThis;

        boolean renderChildren =
                renderType == RenderType.RenderAll ||
                renderType == RenderType.OnlyRenderChildrens;

        if (renderSelf && shouldRenderSelf(viewport)) {
            Bitmap myTexture = getCachedRender(viewport);

            if (myTexture != null) {
                int renderX = getRenderX();
                int renderY = getRenderY();
                int screenX = renderX;
                int screenY = renderY;
                
                if (viewport != null && !isCameraIndependent()) {
                	screenX -= viewport.getX();
                	screenY -= viewport.getY();
                }
                
				Bitmap renderTexture = rotation % 360 == 0 ? myTexture : myTexture.rotate(rotation);
                btp.blendDraw(renderTexture, screenX, screenY, color,
						Math.round((1.0f - transparency) * 255));
                
                if (debug && this instanceof Instance instance && instance.hasAABB()) {
                    Hitbox globalBox = instance.getGlobalAABB();
                    int debugX = globalBox.getX();
                    int debugY = globalBox.getY();
                    
                    if (viewport != null && !isCameraIndependent()) {
                    	debugX -= viewport.getX();
                    	debugY -= viewport.getY();
                    }
                    
                    btp.box(debugX, debugY, debugX + globalBox.getWidth(), debugY + globalBox.getHeight(), 0xffff0000);
                    btp.box(screenX, screenY, screenX + myTexture.w, screenY + myTexture.h, 0xff00ff00);
                }
            }
        }

        if (renderChildren) {
            super.draw(btp, viewport);
        }
    }

    private Bitmap getCachedRender(Hitbox viewport) {
        if (viewport != null && isViewportAwareRender()) {
            return render(viewport);
        }
        if (!isRenderCacheEnabled()) {
            return render(viewport);
        }
        if (cachedRender == null) {
            Bitmap rendered = render(viewport);
            if (rendered != null) {
                // Render çıktıları frame havuzundan gelebilir; cache kalıcı olmalı.
                cachedRender = rendered.clone();
            }
        }
        return cachedRender;
    }

    /** Dynamic subclasses can opt out so per-frame render output stays current. */
    protected boolean isRenderCacheEnabled() {
        return !(parent instanceof Instance parentInstance) || parentInstance.isRenderCacheEnabled();
    }

    /** Subclasses can render only the visible portion for the current viewport. */
    protected boolean isViewportAwareRender() {
        return false;
    }

    protected final void invalidateCachedRender() {
        cachedRender = null;
        for (Node child : getChildren()) {
            if (child instanceof Instance instance) {
                instance.invalidateCachedRender();
            }
        }
    }

    private void invalidateParentRenderCaches() {
        Node current = parent;
        while (current != null) {
            if (current instanceof Instance instance) {
                instance.invalidateCachedRender();
            }
            current = current.getParent();
        }
    }

    @Override
	public int getGlobalX() {
        if (parent instanceof Instance parentInstance) {
            return parentInstance.getGlobalX() + this.x;
        }
        return this.x;
    }

    @Override
    public int getGlobalY() {
        if (parent instanceof Instance parentInstance) {
            return parentInstance.getGlobalY() + this.y;
        }
        return this.y;
    }

    /** Returns the world-space Y coordinate used to sort this instance by depth. */
    public int getGlobalDepthY() {
        return getGlobalY() + (aabb != null ? aabb.getY() + aabb.getHeight() : 0);
    }

    @Override
    public int getRenderX() {    	
        return getGlobalX();
    }

    @Override
    public int getRenderY() {
        return getGlobalY();
    }

    public void setAABB(int width, int height) {
        this.aabb = new Hitbox(0, 0, width, height).setRotation(rotation);
    }

    public boolean hasAABB() {
        return this.aabb != null;
    }

    public int getAABBWidth() {
        return this.aabb != null ? this.aabb.getWidth() : 0;
    }

    public int getAABBHeight() {
        return this.aabb != null ? this.aabb.getHeight() : 0;
    }

    public void setAABBSize(int width, int height) {
        if (this.aabb == null) {
            return;
        }
        this.aabb.setWidth(Math.max(1, width));
        this.aabb.setHeight(Math.max(1, height));
    }
    
    public boolean isSolid() {
		return solid;
	}

	public void setSolid(boolean isSolid) {
		this.solid = isSolid;
	}

	public boolean isAnchored() {
		return this.anchored;
	}

	public void setAnchored(boolean isStatic) {
		this.anchored = isStatic;
	}
	
	public boolean isVisible() {
		return renderType != RenderType.InVisible;
	}
	
	public RenderType getRenderType() {
		return renderType;
	}
	
	public void setRenderType(RenderType renderType) {
		this.renderType = renderType;
	}

	public boolean isSortByY() { return sortByY; }
	public void setSortByY(boolean sortByY) { this.sortByY = sortByY; }
    
    public float getRotation() {
		return rotation;
	}

	public void setRotation(float rotation) {
		this.rotation = rotation;
	}
	
	public int getX() {
		return x;
	}

	public void setX(int x) {
		this.x = x;
	}

	public int getY() {
		return y;
	}

	public void setY(int y) {
		this.y = y;
	}
	
	public void setOffsetX(int x) {
		if (aabb != null)
			aabb.setX(x);
	}
	
	public void setOffsetY(int y) {
		if (aabb != null)
			aabb.setY(y);
	}

	public void setOffsetLocation(int x, int y) {
		this.setOffsetX(x); this.setOffsetY(y);
	}

	public float getScaleX() {
		return scaleX;
	}

	public void setScaleX(float scaleX) {
		this.scaleX = scaleX;
	}

	public float getScaleY() {
		return scaleY;
	}

	public void setScaleY(float scaleY) {
		this.scaleY = scaleY;
	}

	public int getColor() {
		return color;
	}
	
	public void setLocation(int x, int y) {
		this.setX(x); this.setY(y);
	}

	public void setColor(int color) {
		this.color = color;
	}

	public float getTransparency() {
		return transparency;
	}

	public void setTransparency(float transparency) {
		this.transparency = Float.isFinite(transparency)
				? Math.max(0.0f, Math.min(1.0f, transparency)) : 0.0f;
	}

	public List<Instance> findInArea(Hitbox area) {
		List<Instance> result = new ArrayList<>();
		
		for (Node child : getChildren()) {
			if (child instanceof Instance instance && instance.getGlobalAABB() != null && instance.getGlobalAABB().intersects(area)) {
				result.add(instance);
			}
	    }
	    
	    // Eğer çocuklarda yoksa, derinlemesine (recursive) ara
	    for (Node child : getChildren()) {
	    	if (child instanceof Instance instance) {
	    		List<Instance> childResult = instance.findInArea(area);
		        result.addAll(childResult);
	    	}
	    }
	    
	    return result;
	}

    public Hitbox getGlobalAABB() {
        if (aabb == null) return null;
        int globalX = getGlobalX() + aabb.getX();
        int globalY = getGlobalY() + aabb.getY();
        return new Hitbox(globalX, globalY, aabb.getWidth(), aabb.getHeight()).setRotation(rotation);
    }

    @Override
    public List<SettingCategory> getNodeSettings() {
        var list = super.getNodeSettings();

        var key = new SettingCategory.SettingKey(Instance.class, "Instance", ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(0, 1));
        var settingCategory = SettingCategory
                .createSettingCategory(key)
                .addSetting(new Setting<>("X", x, Integer.class, EnumSettingType.TEXT_FIELD).addChangeListener(this::setX))
                .addSetting(new Setting<>("Y", y, Integer.class, EnumSettingType.TEXT_FIELD).addChangeListener(this::setY))
                .addSetting(new Setting<>("Rotation", rotation, Float.class, EnumSettingType.TEXT_FIELD).addChangeListener(this::setRotation))
				.addSetting(new Setting<>("RenderType", this.renderType, RenderType.values(), RenderType.class,
						EnumSettingType.LIST_SELECT).addChangeListener(this::setRenderType))
				.addSetting(new Setting<>("Solid", solid, Boolean.class, EnumSettingType.CHECK_BOX).addChangeListener(this::setSolid))
				.addSetting(new Setting<>("Anchored", anchored, Boolean.class, EnumSettingType.CHECK_BOX).addChangeListener(this::setAnchored))
				.addSetting(new Setting<>("SortByY", sortByY, Boolean.class, EnumSettingType.CHECK_BOX).addChangeListener(this::setSortByY))
				.addSetting(new Setting<>("Color", color, Integer.class, EnumSettingType.COLOR_PICKER).addChangeListener(this::setColor))
				.addSetting(new Setting<>("Transparency", transparency, Float.class, EnumSettingType.TEXT_FIELD).addChangeListener(this::setTransparency));
        
        if (this.aabb != null) {
			settingCategory.addSetting(new Setting<Integer>("Width", aabb.getWidth(), Integer.class, EnumSettingType.TEXT_FIELD).addChangeListener(val -> {
				if (aabb != null) aabb.setWidth(val);
			}))
			.addSetting(new Setting<Integer>("Height", aabb.getHeight(), Integer.class, EnumSettingType.TEXT_FIELD).addChangeListener(val -> {
				if (aabb != null) aabb.setHeight(val);
			}))
			.addSetting(new Setting<Integer>("OffsetX", aabb.getX(), Integer.class, EnumSettingType.TEXT_FIELD).addChangeListener(val -> {
				if (aabb != null) aabb.setX(val);
			}))
			.addSetting(new Setting<Integer>("OffsetY", aabb.getY(), Integer.class, EnumSettingType.TEXT_FIELD).addChangeListener(val -> {
				if (aabb != null) aabb.setY(val);
			}));
		}

        list.add(settingCategory);
        return list;
    }

	@Override
	public Node copy() {
		Instance copy = (Instance) super.copy();
		copy.cachedRender = null;
		copy.OnPropertyChanged.Connect(_ -> {
			copy.invalidateCachedRender();
			copy.invalidateParentRenderCaches();
		});
		
		copy.x = this.x;
		copy.y = this.y;
		copy.scaleX = this.scaleX;
		copy.scaleY = this.scaleY;
		copy.rotation = this.rotation;
		copy.color = this.color;
		copy.transparency = this.transparency;
		copy.solid = this.solid;
		copy.anchored = this.anchored;
		copy.sortByY = this.sortByY;
		copy.renderType = this.renderType;
		
		if (this.aabb != null) {
    		copy.aabb = (Hitbox) this.aabb.getBounds();
    	}
		
		return copy;
	}

	@Override
	public void saveNodeData(DataOutputStream out) throws IOException {
		super.saveNodeData(out);

		out.writeInt(x);
		out.writeInt(y);
		out.writeFloat(scaleX);
		out.writeFloat(scaleY);
		out.writeFloat(rotation);
		out.writeBoolean(aabb != null);
		if (aabb != null) {
			out.writeInt(aabb.getX());
			out.writeInt(aabb.getY());
			out.writeInt(aabb.getWidth());
			out.writeInt(aabb.getHeight());
		}
		out.writeInt(color);
		out.writeBoolean(solid);
		out.writeBoolean(anchored);
		out.writeUTF(renderType.name());
	}

	@Override
	public void loadNodeData(DataInputStream in) throws IOException {
		super.loadNodeData(in);

		this.x = in.readInt();
		this.y = in.readInt();
		this.scaleX = in.readFloat();
		this.scaleY = in.readFloat();
		this.rotation = in.readFloat();
		if (in.readBoolean()) {
			this.aabb = new Hitbox(in.readInt(), in.readInt(), in.readInt(), in.readInt()).setRotation(rotation);
		} else {
			this.aabb = null;
		}
		this.color = in.readInt();
		this.solid = in.readBoolean();
		this.anchored = in.readBoolean();
		this.renderType = RenderType.valueOf(in.readUTF());
	}

	@Override
	public void saveNodeData(Tag.Compound tag) {
		super.saveNodeData(tag);
		tag.putFloat("transparency", transparency);
		tag.putBoolean("sortByY", sortByY);
	}

	@Override
	public void loadNodeData(Tag.Compound tag) {
		super.loadNodeData(tag);
		setTransparency(tag.getFloat("transparency", 0.0f));
		sortByY = tag.getBoolean("sortByY", false);
	}
}
