package me.ramazanenescik04.diken.input;

import me.ramazanenescik04.diken.tools.Point2i;

/** Engine-facing input API implemented by each platform backend. */
public interface InputDevice {
	void update();
	void addListener(IInputListener listener);
	void removeListener(IInputListener listener);
	Point2i getMousePosition();
	boolean isMouseOnScreen();
	boolean isMouseDown(int button);
	boolean isKeyDown(int keyCode);
	boolean isKeyPressed(int keyCode);
	boolean isKeyReleased(int keyCode);
	int getWheelValue();
}
