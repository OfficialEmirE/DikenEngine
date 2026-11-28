package me.ramazanenescik04.diken.game.services;

import java.util.*;

import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.NodeResource;
import me.ramazanenescik04.diken.game.World;
import me.ramazanenescik04.diken.game.event.Event;
import me.ramazanenescik04.diken.game.io.Tag.Compound;
import me.ramazanenescik04.diken.game.nodes.ClickDetector;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.input.InputAction;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.CursorResource;
import me.ramazanenescik04.diken.resource.EnumResource;
import me.ramazanenescik04.diken.resource.ResourceLocator;
import me.ramazanenescik04.diken.tools.Point2i;

public class InputService extends Service {
	private static boolean textTypeMode = false;
	
	// Keyboard listeners
	public final Event OnKeyHandled = new Event();
	public final Event OnKeyDown = new Event();
		
	// Mouse listeners
	public final Event OnMouseHandled = new Event();
	public final Event OnMouseClicked = new Event();
	
	private transient UIService uiService;
	private NodeResource<CursorResource> cursor = new NodeResource<CursorResource>("diken:cursor-3", EnumResource.CURSOR);
	
	public InputService() {
		this("InputService");
	}
	
	public InputService(String name) {
		super(name);
	}

	@Override
	public void update(World world, DikenEngine engine) {
		super.update(world, engine);
		
		if (uiService == null || uiService.world != world)
			uiService = world.getService(UIService.class);
		
		cursor.update(world);
		
		if (cursor.getKey().equals("empty")) {
			engine.setCursor(null);
		} else {
			engine.setCursor(cursor.getResource());
		}
	}
	
	@Override
	public boolean showStudio() {
		return false;
	}

	@Override
	public List<SettingCategory> getNodeSettings() {
		var key = new SettingCategory.SettingKey("inputService", "InputService", ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(0, 3));
		
		var settingCategory = SettingCategory
				.createSettingCategory(key);
		
		var list = super.getNodeSettings();
		list.add(settingCategory);
		return list;
	}
	
	public void setCursor(String cursorResource) {
		cursor.setKey(cursorResource);
	}
	
	public String getCursor() {
		return cursor.getKey();
	}
	
	public Point2i getMousePosition() {
		var position = engine.input.getMousePosition();
		return new Point2i(position.x, position.y);
	}
	
	public Point2i getMouseWorldPosition() {
		var mousePos = this.getMousePosition();
		var floatPos = this.world.screenToWorld(mousePos.x, mousePos.y);
		return new Point2i((int)floatPos.x, (int)floatPos.y);
	}
	
	public boolean isTextTypeMode() {
		return textTypeMode;
	}
	
	public static void setTextTypeMode(boolean b) {
		textTypeMode = b;
	}
	
	public boolean isKeyDown(int key) {
		if (textTypeMode) return false;
		
		return engine.input.isKeyDown(key);
	}
	
	public boolean isKeyPressed(int key) {
		if (textTypeMode) return false;
		
		return engine.input.isKeyPressed(key);
	}
	
	public boolean isKeyReleased(int key) {
		if (textTypeMode) return false;
		
		return engine.input.isKeyReleased(key);
	}

	@Override
	protected void reloadNode() {
		uiService = this.getRootNode().findFirstChildOfClass(UIService.class);
	}

	public void keyHandled(int inputMode, int key, char character) {
		if (uiService != null) {
			uiService.keyHandled(inputMode, key, character);
		}
		
		OnKeyHandled.FireEvent(inputMode, key, character);
		
		if (inputMode == InputAction.PRESSED || inputMode == InputAction.REPEATED) {
			OnKeyDown.FireEvent(key, character);
		}
	}
	
	public void mouseHandled(int inputMode, int x, int y, int clicked) {
		if (uiService != null) {
			uiService.mouseHandled(inputMode, x, y, clicked);
		}
		
		OnMouseHandled.FireEvent(inputMode, x, y, clicked);
		
		if (inputMode == InputAction.PRESSED) {
			OnMouseClicked.FireEvent(x, y, clicked);
			
			this.world.getService(Workspace.class)
				.findByClass(ClickDetector.class)
				.forEach(e -> e.isClicked(world, x, y));;
		}
	}

	@Override
	public void loadNodeData(Compound tag) {
		super.loadNodeData(tag);
		tag.putString("cursor", cursor.getKey());
	}

	@Override
	public void saveNodeData(Compound tag) {
		super.saveNodeData(tag);
		cursor.setKey(tag.getString("cursor", "empty"));
	}
}
