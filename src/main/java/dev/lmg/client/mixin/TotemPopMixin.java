package dev.lmg.client.mixin;

import dev.lmg.client.pvp.TotemPops;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The server's "used a totem" and "died" events, for counting totem pops. Hooked where the game receives them:
 * the totem event is handled right here (particles, sound) and never reaches the entity itself.
 */
@Mixin(ClientPacketListener.class)
public abstract class TotemPopMixin {
	@Inject(method = "handleEntityEvent", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V"))
	private void lmg$entityEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		byte id = packet.getEventId();
		if (id != EntityEvent.PROTECTED_FROM_DEATH && id != EntityEvent.DEATH) return;
		if (!(packet.getEntity(mc.level) instanceof LivingEntity e)) return;
		if (id == EntityEvent.PROTECTED_FROM_DEATH) TotemPops.popped(e);
		else TotemPops.died(e);
	}
}
