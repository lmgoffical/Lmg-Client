package dev.lmg.client.pvp;

import net.minecraft.resources.Identifier;

import java.util.Map;

/**
 * Added to Minecraft's item cooldowns (ItemCooldownsMixin): when each cooldown started and how long it is, so the
 * cooldown panel can show the seconds left. Minecraft itself only keeps this privately.
 */
public interface CooldownTimes {
	/** Cooldown group (usually the item's id) -> {start tick, length in ticks}. */
	Map<Identifier, int[]> lmg$cooldowns();

	/** The cooldowns' own tick counter (what the start ticks count in). */
	int lmg$tick();
}
