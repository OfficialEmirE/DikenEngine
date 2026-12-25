package me.ramazanenescik04.diken.game.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import me.ramazanenescik04.diken.DikenEngine;
import me.ramazanenescik04.diken.game.Node;
import me.ramazanenescik04.diken.game.World;
import me.ramazanenescik04.diken.game.setting.SettingCategory;
import me.ramazanenescik04.diken.scripting.coerce.DontCoerce;

/** Creates and updates property tweens for instances. */
public class TweenService extends Service {
	private final List<Tween> activeTweens = new ArrayList<>();
	private long lastUpdateNanos;

	public TweenService() {
		this("TweenService");
	}

	public TweenService(String name) {
		super(name);
	}

	/** Creates a tween. Supported goals are X, Y, Rotation, ScaleX, ScaleY, Transparency, and Color. */
	public Tween createTween(Node target, TweenInfo info, Map<String, ?> goals) {
		if (target == null || info == null || goals == null || goals.isEmpty()) {
			throw new IllegalArgumentException("Target, TweenInfo, and at least one goal are required");
		}
		Tween tween = new Tween(target, info, goals);
		tween.attach(this);
		tween.setFinishedCallback(() -> activeTweens.remove(tween));
		return tween;
	}

	/** Roblox-style alias for {@link #createTween(Instance, TweenInfo, Map)}. */
	public Tween Create(Node target, TweenInfo info, Map<String, ?> goals) {
		return createTween(target, info, goals);
	}

	@DontCoerce
	void play(Tween tween) {
		if (!activeTweens.contains(tween)) activeTweens.add(tween);
	}
	
	@DontCoerce
	void stop(Tween tween) {
		activeTweens.remove(tween);
	}

	@Override
	public boolean showStudio() {
		return false;
	}

	@Override
	public void update(World world, DikenEngine engine) {
		super.update(world, engine);
		long now = System.nanoTime();
		double deltaSeconds = lastUpdateNanos == 0 ? 0.0 : Math.max(0.0, (now - lastUpdateNanos) / 1_000_000_000.0);
		lastUpdateNanos = now;
		for (Tween tween : new ArrayList<>(activeTweens)) tween.update(deltaSeconds);
	}

	@Override
	public List<SettingCategory> getNodeSettings() {
		var settingCategory = SettingCategory.createSettingCategory(TweenService.class, "TweenService", 9, 3);
		var list = super.getNodeSettings();
		list.add(settingCategory);
		return list;
	}
}
