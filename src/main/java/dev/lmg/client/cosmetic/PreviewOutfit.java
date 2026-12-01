package dev.lmg.client.cosmetic;

import java.util.Map;

/**
 * Added to the player's render data (AvatarRenderStateMixin): an outfit to draw instead of what's equipped.
 * The Cosmetics screen's cards use it to show each cosmetic on you, with your skin. Null = the normal outfit.
 */
public interface PreviewOutfit {
	Map<String, String> lmg$previewOutfit();

	void lmg$setPreviewOutfit(Map<String, String> outfit);
}
