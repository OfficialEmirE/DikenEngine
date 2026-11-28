package me.ramazanenescik04.diken;

import me.ramazanenescik04.diken.game.World;
import me.ramazanenescik04.diken.tools.Size2i;

public interface IEngineListener {
	void engineStarted();
	void worldChanged(World oldScreen, World newScreen);
	void windowResized(Size2i windowSize);
}
