package com.goodcontent.autofadingsurvivalhud.client.physiology;

import com.goodcontent.nutritionandmetabolism.presentation.AspectIdentity;

/** Source-image coordinates shared by the HUD and its resource contract tests. */
public record AspectBadge(String namespace, String path, int u, int v, int width, int height,
                          int textureWidth, int textureHeight) {
    public static AspectBadge of(AspectIdentity aspect) { return of(aspect, false); }
    public static AspectBadge of(AspectIdentity aspect, boolean spiceAvailable) {
        if (aspect == AspectIdentity.ENDURANCE)
            return new AspectBadge(spiceAvailable ? "spices_and_seasoning" : "nutrition_and_metabolism",
                    "textures/gui/spice_badge.png", 0, 0, 18, 18, 18, 18);
        return new AspectBadge("nutrition_and_metabolism", "textures/gui/aspect_badges.png",
                aspect.icon * 18, 0, 18, 18, 144, 18);
    }
}
