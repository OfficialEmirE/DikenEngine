package me.ramazanenescik04.diken.game.services;

/** Timing and easing options shared by a tween. Duration and delay are seconds. */
public final class TweenInfo {
	public enum EasingStyle { Linear, Sine, Quad, Cubic, Quart, Quint, Exponential, Circular, Back, Bounce, Elastic }
	public enum EasingDirection { In, Out, InOut }

	private final double duration;
	private final EasingStyle easingStyle;
	private final EasingDirection easingDirection;
	private final int repeatCount;
	private final boolean reverses;
	private final double delay;

	public TweenInfo(double duration) {
		this(duration, EasingStyle.Quad, EasingDirection.Out, 0, false, 0.0);
	}

	public TweenInfo(double duration, EasingStyle style, EasingDirection direction) {
		this(duration, style, direction, 0, false, 0.0);
	}

	public TweenInfo(double duration, EasingStyle style, EasingDirection direction,
			int repeatCount, boolean reverses, double delay) {
		if (!Double.isFinite(duration) || duration < 0 || !Double.isFinite(delay) || delay < 0 || repeatCount < -1) {
			throw new IllegalArgumentException("Duration and delay must be non-negative; repeatCount must be -1 or greater");
		}
		this.duration = duration;
		this.easingStyle = style == null ? EasingStyle.Quad : style;
		this.easingDirection = direction == null ? EasingDirection.Out : direction;
		this.repeatCount = repeatCount;
		this.reverses = reverses;
		this.delay = delay;
	}

	public double getDuration() { return duration; }
	public EasingStyle getEasingStyle() { return easingStyle; }
	public EasingDirection getEasingDirection() { return easingDirection; }
	public int getRepeatCount() { return repeatCount; }
	public boolean isReverses() { return reverses; }
	public double getDelay() { return delay; }
}
