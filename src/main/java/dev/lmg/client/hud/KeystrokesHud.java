package dev.lmg.client.hud;

import dev.lmg.client.LmgConfig;
import dev.lmg.client.feature.Visuals;
import dev.lmg.client.render.Draw;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

/**
 * Keystrokes: your movement keys, the mouse buttons (with clicks per second) and jump, lighting up in your accent
 * colour while held. Shows whatever keys you've bound, so ESDF players see E S D F.
 */
public class KeystrokesHud implements HudElement {
	private static final int KEY = 18, GAP = 2, W = KEY * 3 + GAP * 2;
	/** How lit each key is (0..1), easing in and out: W A S D, left, right, jump. */
	private final float[] lit = new float[7];
	private long lastMs = -1;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LmgConfig c = LmgConfig.get();
		if (!c.keystrokes || mc.player == null || mc.gui.hud.isHidden()) return;
		boolean sample = HudLayout.editing;
		long now = Util.getMillis();
		float dt = lastMs < 0 ? 0 : Math.min(0.1f, (now - lastMs) / 1000f);
		lastMs = now;

		var o = mc.options;
		KeyMapping[] keys = {o.keyUp, o.keyLeft, o.keyDown, o.keyRight, o.keyAttack, o.keyUse, o.keyJump};
		for (int i = 0; i < keys.length; i++) {
			boolean down = sample ? i == 0 || i == 4 : keys[i].isDown();
			lit[i] = Draw.approach(lit[i], down ? 1f : 0f, 18f, dt);
		}

		int h = KEY * 2 + GAP + (c.keystrokesMouse ? GAP + KEY : 0) + (c.keystrokesSpace ? GAP + 10 : 0);
		int[] at = HudLayout.place(HudLayout.Element.KEYS, 6, HudLayout.below(6, 6 + W, 6, HudLayout.Element.HUD_BAR, HudLayout.Element.STATUS), W, h, g.guiWidth(), g.guiHeight());
		HudLayout.report(HudLayout.Element.KEYS, at[0], at[1], W, h);
		int x = at[0], y = at[1];
		Font font = mc.font;

		key(g, font, x + KEY + GAP, y, KEY, KEY, label(keys[0]), null, lit[0]);
		y += KEY + GAP;
		key(g, font, x, y, KEY, KEY, label(keys[1]), null, lit[1]);
		key(g, font, x + KEY + GAP, y, KEY, KEY, label(keys[2]), null, lit[2]);
		key(g, font, x + (KEY + GAP) * 2, y, KEY, KEY, label(keys[3]), null, lit[3]);
		y += KEY + GAP;
		if (c.keystrokesMouse) {
			int mw = (W - GAP) / 2;
			String lc = null, rc = null;
			if (c.keystrokesCps) {
				lc = (sample ? 11 : Visuals.leftCps()) + " CPS";
				rc = (sample ? 4 : Visuals.rightCps()) + " CPS";
			}
			key(g, font, x, y, mw, KEY, "LMB", lc, lit[4]);
			key(g, font, x + W - mw, y, mw, KEY, "RMB", rc, lit[5]);
			y += KEY + GAP;
		}
		if (c.keystrokesSpace) {
			key(g, font, x, y, W, 10, null, null, lit[6]);
			int lineCol = Draw.lerpRgb(HudCard.TEXT, 0x0E0E12, lit[6]);
			g.fill(x + W / 2 - 8, y + 4, x + W / 2 + 8, y + 5, Draw.withAlpha(lineCol, 1f));
		}
	}

	/** The key's own name, short: "W", "Space", "LMB"... long names are cut to fit. */
	private static String label(KeyMapping k) {
		String s = k.getTranslatedKeyMessage().getString();
		return s.length() > 3 ? s.substring(0, 3) : s;
	}

	private static void key(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String text, String small, float lit) {
		int acc = LmgConfig.get().accentRgb();
		int bg = Draw.lerpRgb(0x0E0E12, acc, lit);
		Draw.roundRect(g, x, y, x + w, y + h, 4, Draw.withAlpha(bg, 0.72f + 0.2f * lit));
		if (text == null) return;
		int col = Draw.withAlpha(Draw.lerpRgb(HudCard.TEXT, 0x0E0E12, lit), 1f);
		if (small == null) {
			g.text(font, text, x + w / 2 - font.width(text) / 2, y + h / 2 - 4, col, false);
		} else {
			Draw.scaledText(g, font, text, x + w / 2f, y + 2, 0.75f, col);
			Draw.scaledText(g, font, small, x + w / 2f, y + 10, 0.75f, col);
		}
	}
}
