package dev.lmg.client.mixin;

import dev.lmg.client.pvp.CooldownTimes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

/** Remembers when each item cooldown started and how long it is (for the cooldown panel). */
@Mixin(ItemCooldowns.class)
public abstract class ItemCooldownsMixin implements CooldownTimes {
	@Shadow
	private int tickCount;

	@Unique
	private final Map<Identifier, int[]> lmg$started = new HashMap<>();

	@Inject(method = "addCooldown(Lnet/minecraft/resources/Identifier;I)V", at = @At("TAIL"))
	private void lmg$added(Identifier group, int ticks, CallbackInfo ci) {
		if (ticks > 0) lmg$started.put(group, new int[]{tickCount, ticks});
		else lmg$started.remove(group);
	}

	@Inject(method = "removeCooldown", at = @At("TAIL"))
	private void lmg$removed(Identifier group, CallbackInfo ci) {
		lmg$started.remove(group);
	}

	@Override
	public Map<Identifier, int[]> lmg$cooldowns() {
		return lmg$started;
	}

	@Override
	public int lmg$tick() {
		return tickCount;
	}
}
