package dev.lmg.client.mixin;

import dev.lmg.client.emote.Emote;
import dev.lmg.client.emote.EmoteHolder;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Lets a player's render data carry the emote they're doing, and an outfit to preview (Cosmetics cards). */
@Mixin(AvatarRenderState.class)
public abstract class AvatarRenderStateMixin implements EmoteHolder, dev.lmg.client.cosmetic.PreviewOutfit {
	@Unique
	private java.util.Map<String, String> lmg$previewOutfit;

	@Override
	public java.util.Map<String, String> lmg$previewOutfit() {
		return lmg$previewOutfit;
	}

	@Override
	public void lmg$setPreviewOutfit(java.util.Map<String, String> outfit) {
		lmg$previewOutfit = outfit;
	}

	@Unique
	private Emote lmg$emote;
	@Unique
	private float lmg$emoteTime;

	@Override
	public Emote lmg$emote() {
		return lmg$emote;
	}

	@Override
	public float lmg$emoteTime() {
		return lmg$emoteTime;
	}

	@Override
	public void lmg$setEmote(Emote emote, float seconds) {
		lmg$emote = emote;
		lmg$emoteTime = seconds;
	}
}
