package dev.lmg.client.hud;

import dev.lmg.client.LmgConfig;
import dev.lmg.client.pvp.CooldownTimes;
import dev.lmg.client.render.Draw;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Items you can't use again yet (ender pearl, wind charge, chorus fruit, a shield an axe knocked down...), with seconds left. */
public class CooldownHud implements HudElement {
	private static final int ROW = 18, BAR = 46;
	private final Map<Identifier, ItemStack> icons = new HashMap<>();

	private record Shown(ItemStack icon, float left, float total) {}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LmgConfig c = LmgConfig.get();
		if (!c.cooldownHud || mc.player == null || mc.gui.hud.isHidden()) return;
		List<Shown> list = new ArrayList<>();
		if (HudLayout.editing) {
			list.add(new Shown(icon(Identifier.withDefaultNamespace("ender_pearl")), 13, 20));
			list.add(new Shown(icon(Identifier.withDefaultNamespace("wind_charge")), 4, 10));
		} else if (mc.player.getCooldowns() instanceof CooldownTimes times) {
			float now = times.lmg$tick() + delta.getGameTimeDeltaPartialTick(false);
			var it = times.lmg$cooldowns().entrySet().iterator();
			while (it.hasNext()) {
				var e = it.next();
				int[] t = e.getValue();
				float left = t[0] + t[1] - now;
				if (left <= 0) {
					it.remove();
					continue;
				}
				list.add(new Shown(icon(e.getKey()), left, t[1]));
			}
		}
		if (list.isEmpty()) return;

		Font font = mc.font;
		int w = 6 + 16 + 4 + BAR + 4 + font.width("00.0s") + 6, h = list.size() * ROW + 4;
		int[] at = HudLayout.place(HudLayout.Element.COOLDOWNS, g.guiWidth() / 2 - w - 14, g.guiHeight() / 2 + 10, w, h, g.guiWidth(), g.guiHeight());
		HudLayout.report(HudLayout.Element.COOLDOWNS, at[0], at[1], w, h);
		HudCard.draw(g, at[0], at[1], w, h);
		int acc = c.accentRgb();
		int x = at[0], y = at[1] + 2;
		for (Shown s : list) {
			if (s.icon() != null) g.item(s.icon(), x + 5, y + 1);
			int bx = x + 6 + 16 + 4, by = y + 7;
			float frac = Math.max(0f, Math.min(1f, s.left() / Math.max(1f, s.total())));
			Draw.roundRect(g, bx, by, bx + BAR, by + 4, 2, Draw.withAlpha(0x000000, 0.5f));
			Draw.roundRect(g, bx, by, bx + Math.max(3, Math.round(BAR * frac)), by + 4, 2, Draw.withAlpha(acc, 1f));
			String secs = String.format(Locale.ROOT, "%.1fs", s.left() / 20f);
			g.text(font, secs, x + w - 6 - font.width(secs), y + 5, 0xFF000000 | HudCard.TEXT, false);
			y += ROW;
		}
	}

	/** The item a cooldown belongs to (its group is normally the item's id), or null for groups that aren't items. */
	private ItemStack icon(Identifier group) {
		return icons.computeIfAbsent(group, id -> {
			Item item = BuiltInRegistries.ITEM.getValue(id);
			return item == Items.AIR ? null : new ItemStack(item);
		});
	}
}
