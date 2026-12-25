package me.ramazanenescik04.diken.game.services;

import java.util.LinkedHashMap;
import java.util.Map;

import me.ramazanenescik04.diken.game.Node;
import me.ramazanenescik04.diken.game.event.Event;
import me.ramazanenescik04.diken.gui.UDim2;

/** Animates supported numeric properties on an {@link Instance}. */
public final class Tween {
	public enum PlaybackState { Begin, Playing, Paused, Completed, Cancelled }

	public final Event Completed = new Event();
	private final Node target;
	private final TweenInfo info;
	private final Map<String, Object> goals = new LinkedHashMap<>();
	private final Map<String, Object> starts = new LinkedHashMap<>();
	private TweenService service;
	private Runnable finishedCallback;
	private PlaybackState state = PlaybackState.Begin;
	private double elapsed;

	Tween(Node target, TweenInfo info, Map<String, ?> goals) {
		this.target = target;
		this.info = info;
		for (var entry : goals.entrySet()) {
			String property = entry.getKey();
			if (property == null || property.isBlank()) throw new IllegalArgumentException("Tween property name cannot be blank");
			Object current = target.getProperty(property);
			Object goal = entry.getValue();
			if (current instanceof Number && goal instanceof Number value && Double.isFinite(value.doubleValue())) {
				this.goals.put(property, property.equalsIgnoreCase("Color") ? Integer.toUnsignedLong(value.intValue()) : value.doubleValue());
			} else if (current instanceof UDim2 && goal instanceof UDim2 udim2) {
				this.goals.put(property, copy(udim2));
			} else {
				throw new IllegalArgumentException("Tween goal type does not match property " + property);
			}
		}
	}

	void attach(TweenService service) { this.service = service; }
	void setFinishedCallback(Runnable callback) { this.finishedCallback = callback; }

	public Node getTarget() { return target; }
	public TweenInfo getInfo() { return info; }
	public PlaybackState getPlaybackState() { return state; }

	public void play() {
		if (state == PlaybackState.Playing) return;
		if (state == PlaybackState.Begin || state == PlaybackState.Completed || state == PlaybackState.Cancelled) {
			starts.clear();
			for (String property : goals.keySet()) starts.put(property, readProperty(property));
			elapsed = 0.0;
		}
		state = PlaybackState.Playing;
		service.play(this);
	}

	public void Play() { play(); }

	public void pause() {
		if (state == PlaybackState.Playing) state = PlaybackState.Paused;
	}

	public void Pause() { pause(); }

	public void cancel() {
		if (state == PlaybackState.Completed || state == PlaybackState.Cancelled) return;
		state = PlaybackState.Cancelled;
		service.stop(this);
		fireFinished();
	}

	public void Cancel() { cancel(); }

	void update(double deltaSeconds) {
		if (state != PlaybackState.Playing) return;
		elapsed += deltaSeconds;
		if (elapsed < info.getDelay()) return;

		double activeTime = elapsed - info.getDelay();
		double duration = info.getDuration();
		if (duration == 0.0) {
			apply(1.0, false);
			finish(PlaybackState.Completed);
			return;
		}

		long cycle = (long) Math.floor(activeTime / duration);
		boolean infinite = info.getRepeatCount() == -1;
		long totalCycles = infinite ? Long.MAX_VALUE : (long) info.getRepeatCount() + 1;
		if (cycle >= totalCycles) {
			boolean reverse = info.isReverses() && ((totalCycles - 1) % 2 == 1);
			apply(reverse ? 0.0 : 1.0, reverse);
			finish(PlaybackState.Completed);
			return;
		}

		double progress = (activeTime - cycle * duration) / duration;
		boolean reverse = info.isReverses() && (cycle % 2 == 1);
		apply(progress, reverse);
	}

	private void apply(double progress, boolean reverse) {
		double eased = ease(progress, info.getEasingStyle(), info.getEasingDirection());
		if (reverse) eased = 1.0 - eased;
		for (var entry : goals.entrySet()) {
			Object start = starts.get(entry.getKey());
			if (entry.getKey().equalsIgnoreCase("Color")) {
				writeColor(((Number) start).intValue(), ((Number) entry.getValue()).intValue(), eased);
			} else if (start instanceof UDim2 from && entry.getValue() instanceof UDim2 to) {
				writeUDim2(entry.getKey(), from, to, eased);
			} else {
				double from = (Double) start;
				double to = (Double) entry.getValue();
				writeProperty(entry.getKey(), from + (to - from) * eased);
			}
		}
	}

	private void writeColor(int from, int to, double alpha) {
		int color = 0;
		for (int shift = 0; shift <= 24; shift += 8) {
			int a = (from >>> shift) & 0xff;
			int b = (to >>> shift) & 0xff;
			color |= ((int) Math.round(a + (b - a) * alpha) & 0xff) << shift;
		}
		target.setProperty(findColorProperty(), color);
	}

	private Object readProperty(String property) {
		Object current = target.getProperty(property);
		if (current instanceof UDim2 udim2) return copy(udim2);
		Number number = (Number) current;
		return property.equalsIgnoreCase("Color") ? Integer.toUnsignedLong(number.intValue()) : number.doubleValue();
	}

	private void writeUDim2(String property, UDim2 from, UDim2 to, double alpha) {
		double sx = lerp(from.x.scale, to.x.scale, alpha);
		int ox = (int) Math.round(lerp(from.x.offset, to.x.offset, alpha));
		double sy = lerp(from.y.scale, to.y.scale, alpha);
		int oy = (int) Math.round(lerp(from.y.offset, to.y.offset, alpha));
		target.setProperty(property, new UDim2(sx, ox, sy, oy));
	}

	private static double lerp(double from, double to, double alpha) { return from + (to - from) * alpha; }
	private static UDim2 copy(UDim2 value) { return new UDim2(value.x.scale, value.x.offset, value.y.scale, value.y.offset); }

	private void writeProperty(String property, double value) {
		Object current = target.getProperty(property);
		Object next;
		if (current instanceof Integer) next = (int) Math.round(value);
		else if (current instanceof Long) next = Math.round(value);
		else if (current instanceof Float) next = (float) value;
		else if (current instanceof Double) next = value;
		else throw new IllegalArgumentException("Tween property is not numeric: " + property);
		target.setProperty(property, next);
	}

	private String findColorProperty() {
		for (String property : goals.keySet()) if (property.equalsIgnoreCase("Color")) return property;
		throw new IllegalStateException("Color goal is missing");
	}

	private void finish(PlaybackState finalState) {
		state = finalState;
		service.stop(this);
		fireFinished();
	}

	private void fireFinished() {
		if (finishedCallback != null) finishedCallback.run();
		Completed.FireEvent(state);
	}

	private static double ease(double t, TweenInfo.EasingStyle style, TweenInfo.EasingDirection direction) {
		t = Math.max(0.0, Math.min(1.0, t));
		if (style == TweenInfo.EasingStyle.Linear) return t;
		boolean inOut = direction == TweenInfo.EasingDirection.InOut;
		if (direction == TweenInfo.EasingDirection.Out) return 1.0 - easeIn(1.0 - t, style);
		if (!inOut) return easeIn(t, style);
		return t < 0.5 ? easeIn(t * 2.0, style) / 2.0 : 1.0 - easeIn((1.0 - t) * 2.0, style) / 2.0;
	}

	private static double easeIn(double t, TweenInfo.EasingStyle style) {
		return switch (style) {
			case Linear -> t;
			case Sine -> 1.0 - Math.cos(t * Math.PI / 2.0);
			case Quad -> t * t;
			case Cubic -> t * t * t;
			case Quart -> t * t * t * t;
			case Quint -> t * t * t * t * t;
			case Exponential -> t == 0.0 ? 0.0 : Math.pow(2.0, 10.0 * t - 10.0);
			case Circular -> 1.0 - Math.sqrt(1.0 - t * t);
			case Back -> 2.70158 * t * t * t - 1.70158 * t * t;
			case Bounce -> 1.0 - bounceOut(1.0 - t);
			case Elastic -> t == 0.0 || t == 1.0 ? t : -Math.pow(2.0, 10.0 * t - 10.0) * Math.sin((t * 10.0 - 10.75) * (2.0 * Math.PI / 3.0));
		};
	}

	private static double bounceOut(double t) {
		double n = 7.5625, d = 2.75;
		if (t < 1.0 / d) return n * t * t;
		if (t < 2.0 / d) { t -= 1.5 / d; return n * t * t + 0.75; }
		if (t < 2.5 / d) { t -= 2.25 / d; return n * t * t + 0.9375; }
		t -= 2.625 / d;
		return n * t * t + 0.984375;
	}
}
