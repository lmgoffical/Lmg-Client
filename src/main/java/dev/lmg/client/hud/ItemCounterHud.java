package dev.lmg.client.hud;

import dev.lmg.client.LmgConfig;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * How many of the PvP items you carry: totems, golden apples, pearls, arrows... Only kinds you have show up.
 * Counted once a game tick, not every frame.
 */
public class ItemCounterHud implements HudElement {
	private static final int CELL = 18, GAP = 2, COLS = 4;

	private List<String> builtFrom;
	private Item[] items = new Item[0];
	private ItemStack[] icons = new ItemStack[0];
	private final int[] counts = new int[LmgConfig.ITEM_COUNTER_CHOICES.length];
	private int countedAt = Integer.MIN_VALUE;

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LmgConfig c = LmgConfig.get();
		if (!c.itemCounter || mc.player == null || mc.gui.hud.isHidden()) return;
		boolean sample = HudLayout.editing;
		if (builtFrom == null || !builtFrom.equals(c.itemCounterItems)) build(c.itemCounterItems);
		if (!sample && mc.player.tickCount != countedAt) {
			count(mc.player.getInventory());
			countedAt = mc.player.tickCount;
		}

		Font font = mc.font;
		int shown = 0;
		for (int i = 0; i < items.length; i++) if ((sample ? sampleCount(i) : counts[i]) > 0) shown++;
		if (shown == 0) return;
		// slots like the inventory's, count in the corner, up to four in a row
		int cols = Math.min(COLS, shown), rows = (shown + COLS - 1) / COLS;
		int w = 5 + cols * CELL + (cols - 1) * GAP + 5, h = 4 + rows * CELL + (rows - 1) * GAP + 4;
		int[] at = HudLayout.place(HudLayout.Element.ITEMS, g.guiWidth() - w - 6, HudLayout.below(g.guiWidth() - w - 6, g.guiWidth() - 6, 6,
				HudLayout.Element.HUD_BAR, HudLayout.Element.MINIMAP, HudLayout.Element.POTIONS), w, h, g.guiWidth(), g.guiHeight());
		HudLayout.report(HudLayout.Element.ITEMS, at[0], at[1], w, h);
		HudCard.draw(g, at[0], at[1], w, h);
		int k = 0;
		for (int i = 0; i < items.length; i++) {
			int n = sample ? sampleCount(i) : counts[i];
			if (n <= 0) continue;
			int cx = at[0] + 5 + (k % COLS) * (CELL + GAP), cy = at[1] + 4 + (k / COLS) * (CELL + GAP);
			g.item(icons[i], cx + 1, cy + 1);
			String s = n > 999 ? "999+" : String.valueOf(n);
			// red when you're down to your last one
			int col = n == 1 && !sample ? 0xFF6B6B : 0xFFFFFF;
			g.text(font, s, cx + CELL - font.width(s), cy + CELL - 8, 0xFF000000 | col, true);
			k++;
		}
	}

	private static int sampleCount(int i) {
		return switch (i) {
			case 0 -> 2;
			case 1 -> 16;
			case 3 -> 12;
			case 5 -> 64;
			default -> 0;
		};
	}

	/** Turns the chosen ids into items (in the settings' order), skipping any this game doesn't have. */
	private void build(List<String> chosen) {
		builtFrom = new ArrayList<>(chosen);
		List<Item> out = new ArrayList<>();
		for (String[] choice : LmgConfig.ITEM_COUNTER_CHOICES) {
			if (!chosen.contains(choice[0])) continue;
			Identifier id = Identifier.tryParse(choice[0]);
			Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
			if (item != Items.AIR) out.add(item);
		}
		items = out.toArray(new Item[0]);
		icons = new ItemStack[items.length];
		for (int i = 0; i < items.length; i++) icons[i] = new ItemStack(items[i]);
		countedAt = Integer.MIN_VALUE;
	}

	private void count(Inventory inv) {
		java.util.Arrays.fill(counts, 0);
		for (int slot = 0; slot < inv.getContainerSize(); slot++) {
			ItemStack st = inv.getItem(slot);
			if (st.isEmpty()) continue;
			Item it = st.getItem();
			// every kind of arrow counts as arrows
			if (it == Items.SPECTRAL_ARROW || it == Items.TIPPED_ARROW) it = Items.ARROW;
			for (int i = 0; i < items.length; i++) {
				if (items[i] == it) {
					counts[i] += st.getCount();
					break;
				}
			}
		}
	}
}
