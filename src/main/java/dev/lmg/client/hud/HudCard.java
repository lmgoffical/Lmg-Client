package dev.lmg.client.hud;

import dev.lmg.client.LmgConfig;
import dev.lmg.client.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The look every small Lmg panel shares: a dark rounded card with a strip of your accent colour on the left. */
final class HudCard {
	static final int TEXT = 0xE8EDF5, DIM = 0x9DAAC0;

	private HudCard() {}

	static void draw(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Draw.roundRect(g, x, y, x + w, y + h, 5, Draw.withAlpha(0x0E0E12, 0.72f));
		g.fill(x, y + 4, x + 2, y + h - 4, Draw.withAlpha(LmgConfig.get().accentRgb(), 0.9f));
	}
}
