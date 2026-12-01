package dev.lmg.client.hud;

import dev.lmg.client.LmgConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** "Sprinting (toggled)", "Sneaking"... so you can see what toggle sprint and toggle sneak are doing. */
public class StatusHud implements HudElement {
	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LmgConfig c = LmgConfig.get();
		if (!c.statusHud || mc.player == null || mc.gui.hud.isHidden()) return;
		String text;
		if (HudLayout.editing) {
			text = "Sprinting (toggled)";
		} else {
			var o = mc.options;
			var p = mc.player;
			// with a toggle on, the key reads as held while the toggle is on
			if (p.isShiftKeyDown()) text = o.toggleCrouch().get() && o.keyShift.isDown() ? "Sneaking (toggled)" : "Sneaking";
			else if (p.isSprinting()) text = o.toggleSprint().get() && o.keySprint.isDown() ? "Sprinting (toggled)" : "Sprinting";
			else if (o.toggleSprint().get() && o.keySprint.isDown()) text = "Sprint toggled";
			else text = null;
		}
		if (text == null) return;
		Font font = mc.font;
		int w = 8 + font.width(text) + 8, h = 15;
		int[] at = HudLayout.place(HudLayout.Element.STATUS, 6, HudLayout.below(6, 6 + w, 6, HudLayout.Element.HUD_BAR), w, h, g.guiWidth(), g.guiHeight());
		HudLayout.report(HudLayout.Element.STATUS, at[0], at[1], w, h);
		HudCard.draw(g, at[0], at[1], w, h);
		g.text(font, text, at[0] + 8, at[1] + 4, 0xFF000000 | HudCard.TEXT, false);
	}
}
