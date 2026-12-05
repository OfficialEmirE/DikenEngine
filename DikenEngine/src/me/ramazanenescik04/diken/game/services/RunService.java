package me.ramazanenescik04.diken.game.services;

import java.util.List;

import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.World;
import me.ramazanenescik04.diken.game.setting.EnumSettingType;
import me.ramazanenescik04.diken.game.setting.Setting;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.resource.ArrayBitmap;
import me.ramazanenescik04.diken.resource.ResourceLocator;
import me.ramazanenescik04.diken.scripting.Script;

public class RunService extends Service {
	private boolean running, runScriptEvent;
	private boolean paused;
	
	public RunService() {
		this(null, "RunService");
	}
	
	public RunService(World world) {
		this(world, "RunService");
	}

	public RunService(World world, String name) {
		super(name);
		this.world = world;
	}

	@Override
	public void update(World world, DikenEngine engine) {
		super.update(world, engine);
		
		if (runScriptEvent) {
			world.reloadNodes();
			world.startScripts();
			this.runScriptEvent = false;
		}
	}

	public boolean isRunning() {
		return running;
	}
	
	public boolean isPaused() {
		return paused;
	}
	
	public void setPaused(boolean b) {
		this.paused = b;
	}

	public void run() {
		this.running = true;
		this.runScriptEvent = true;
	}
	
	public void stop() {
		this.running = false;
		this.runScriptEvent = false;
		if (this.world == null) return;

		List<Script> scripts = this.world.getRoot().findByClass(Script.class);
		for (Script script : scripts) {
			script.stop();
		}
		this.world.disposeNodes();
	}
	
	public void restart() {
		stop();
		run();
	}
	
	@Override
	public boolean showStudio() {
		return false;
	}

	@Override
	public List<SettingCategory> getNodeSettings() {
		var key = new SettingCategory.SettingKey(RunService.class, "RunService", ((ArrayBitmap) ResourceLocator.getResource("editor_icons")).getBitmap(1, 3));
		
		var settingCategory = SettingCategory
				.createSettingCategory(key)
				.addSetting(new Setting<>("Running", this.running, Boolean.class, EnumSettingType.CHECK_BOX).setChangeable(false))
				.addSetting(new Setting<>("Paused", this.paused, Boolean.class, EnumSettingType.CHECK_BOX).setChangeable(false));
		
		var list = super.getNodeSettings();
		list.add(settingCategory);
		return list;
	}
}
