package dev.lmg.client.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.lmg.client.LmgConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import dev.lmg.client.sync.AvatarSync;

import java.util.Map;

/**
 * Draws the cosmetics YOU have equipped, and those of other Lmg players who chose to share theirs. Every cosmetic is a
 * data model from the catalog or an imported Blockbench model; see CosmeticRenderer.
 * Capes are handled separately by the vanilla cape layer (AvatarRendererMixin).
 */
public class CosmeticsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	public CosmeticsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	/** True when this render state is the local player (you), not someone else. */
	public static boolean isYou(AvatarRenderState state) {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && state.id == mc.player.getId();
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, AvatarRenderState state, float yRot, float xRot) {
		if (state.isInvisible) return;
		Map<String, String> equipped, colors;
		float glassesY, glassesZ;
		Map<String, String> preview = state instanceof PreviewOutfit po ? po.lmg$previewOutfit() : null;
		if (preview != null) {
			// a Cosmetics card showing one cosmetic on you: just that, in your colours and glasses fit
			equipped = preview;
			colors = LmgConfig.get().cosmeticColors;
			glassesY = LmgConfig.get().glassesY;
			glassesZ = LmgConfig.get().glassesZ;
		} else if (isYou(state)) {
			if (LmgConfig.get().hideCosmetics) return;
			equipped = LmgConfig.get().equipped;
			colors = LmgConfig.get().cosmeticColors;
			glassesY = LmgConfig.get().glassesY;
			glassesZ = LmgConfig.get().glassesZ;
		} else {
			// another Lmg player who shared their cosmetics (only drawn within the set distance)
			int range = LmgConfig.OTHERS_RANGES[LmgConfig.get().othersRange];
			if (state.distanceToCameraSq > (double) range * range) return;
			AvatarSync.Shared shared = sharedFor(state.id);
			if (shared == null) return;
			equipped = shared.equipped();
			colors = shared.colors();
			glassesY = shared.glassesY();
			glassesZ = shared.glassesZ();
		}
		boolean elytra = state.chestEquipment.is(Items.ELYTRA) || state.isFallFlying;
		for (Map.Entry<String, String> e : equipped.entrySet()) {
			if ("capes".equals(e.getKey())) continue;
			CosmeticModel model = CosmeticRegistry.get(e.getValue());
			if (model == null || model.parts.isEmpty()) continue;
			if (elytra && model.hideWithElytra) continue;
			// glasses: moved to fit the wearer's eyes; tails: start just outside the cape when one is showing
			float nudgeY = 0, nudgeZ = 0;
			if ("glasses".equals(e.getKey())) {
				nudgeY = glassesY;
				nudgeZ = -glassesZ;
			} else if (("tails".equals(e.getKey()) || "backs".equals(e.getKey())) && state.showCape && state.skin != null && state.skin.cape() != null) {
				nudgeZ = 1.4f;
			}
			CosmeticRenderer.render(pose, nodes, light, state, getParentModel(), model,
					CosmeticRegistry.colorFor(model, colors.get(model.id), state.ageInTicks), nudgeY, nudgeZ);
		}
	}

	/** Shared cosmetics of the player with this entity id, if they shared any. */
	public static AvatarSync.Shared sharedFor(int entityId) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return null;
		Entity e = mc.level.getEntity(entityId);
		return e instanceof Player p ? AvatarSync.get(p.getUUID()) : null;
	}
}
