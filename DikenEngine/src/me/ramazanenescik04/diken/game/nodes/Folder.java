package me.ramazanenescik04.diken.game.nodes;

import java.util.List;

import me.ramazanenescik04.diken.game.Node;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.ResourceLocator;

/**
 * Represents the `Folder` type within the DikenEngine `game.nodes` package.
 */
public class Folder extends Node {
	public Folder() {
		this("Folder");
	}

	public Folder(String name) {
		super(name);
	}
	
	@Override
	public List<SettingCategory> getNodeSettings() {
		var key = new SettingCategory.SettingKey(Folder.class, "Folder", ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(6, 1));
		
		var settingCategory = SettingCategory
				.createSettingCategory(key);
		
		var list = super.getNodeSettings();
		list.add(settingCategory);
		return list;
	}

}
