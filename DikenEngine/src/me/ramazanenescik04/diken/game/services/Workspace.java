package me.ramazanenescik04.diken.game.services;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import me.ramazanenescik04.diken.game.Instance;
import me.ramazanenescik04.diken.game.Node;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.gui.hitbox.Hitbox;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.Bitmap;
import me.ramazanenescik04.diken.resource.ResourceLocator;

public class Workspace extends Service {
	public Workspace() {
		this("Workspace");
	}

	public Workspace(String name) {
		super(name);
	}
	
	public void draw(Bitmap sceneBitmap, Hitbox viewport) {
		OnPreRender.FireEvent();

		// Scene instances use their world Y position as their default depth.
		// Z Index remains the tie-breaker for objects on the same row.
		List<Node> sortedChildren = new ArrayList<>(getChildren());
		sortedChildren.sort((first, second) -> {
			if (first instanceof Instance firstInstance && second instanceof Instance secondInstance
					&& firstInstance.isSortByY() && secondInstance.isSortByY()) {
				int yOrder = Integer.compare(getDepthY(firstInstance), getDepthY(secondInstance));
				return yOrder != 0 ? yOrder : Integer.compare(first.getZIndex(), second.getZIndex());
			}
			return Comparator.comparingInt(Node::getZIndex).compare(first, second);
		});
		for (Node child : sortedChildren) {
			child.draw(sceneBitmap, viewport);
		}
		OnPostRender.FireEvent();
	}

	private int getDepthY(Instance instance) {
		return instance.getGlobalDepthY();
	}
	
	@Override
	public boolean showStudio() {
		return true;
	}

	@Override
	public List<SettingCategory> getNodeSettings() {
		var key = new SettingCategory.SettingKey(Workspace.class, "Workspace", ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(9, 1));
		
		var settingCategory = SettingCategory
				.createSettingCategory(key);
		
		var list = super.getNodeSettings();
		list.add(settingCategory);
		return list;
	}

	public List<Instance> findInArea(Hitbox area) {
		List<Instance> result = new ArrayList<>();
		
		for (Node child : getChildren()) {
			if (child instanceof Instance instance && instance.getGlobalAABB() != null && instance.getGlobalAABB().intersects(area)) {
				result.add(instance);
			}
	    }
	    
	    for (Node child : getChildren()) {
	    	if (child instanceof Instance instance) {
	    		List<Instance> childResult = instance.findInArea(area);
		        result.addAll(childResult);
	    	}
	    }
	    
	    return result;
	}
}
