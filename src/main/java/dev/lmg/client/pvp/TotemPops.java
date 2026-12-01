package dev.lmg.client.pvp;

import dev.lmg.client.LmgConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * How many totems each player has popped since they last died (from the pop the server already shows everyone).
 * Shown on the target info panel, and optionally as a line in chat.
 */
public final class TotemPops {
	private static final Map<UUID, Integer> POPS = new HashMap<>();
	private static Object level;

	private TotemPops() {}

	/** The server says this entity just used a totem. */
	public static void popped(LivingEntity e) {
		if (!(e instanceof Player p)) return;
		forgetIfNewWorld();
		int n = POPS.merge(p.getUUID(), 1, Integer::sum);
		Minecraft mc = Minecraft.getInstance();
		if (LmgConfig.get().totemPops && LmgConfig.get().totemPopChat && mc.player != null && p != mc.player) {
			mc.player.sendSystemMessage(Component.literal("")
					.append(Component.literal("[Lmg] ").withStyle(ChatFormatting.GOLD))
					.append(p.getDisplayName())
					.append(Component.literal(" popped " + (n == 1 ? "a totem" : n + " totems")).withStyle(ChatFormatting.GRAY)));
		}
	}

	/** The server says this entity died: its count starts again. */
	public static void died(LivingEntity e) {
		if (e instanceof Player p) POPS.remove(p.getUUID());
	}

	/** Totems this player has popped since they last died (0 if none, or if the setting is off). */
	public static int of(LivingEntity e) {
		if (!LmgConfig.get().totemPops || !(e instanceof Player p)) return 0;
		forgetIfNewWorld();
		return POPS.getOrDefault(p.getUUID(), 0);
	}

	private static void forgetIfNewWorld() {
		Object now = Minecraft.getInstance().level;
		if (now != level) {
			POPS.clear();
			level = now;
		}
	}
}
