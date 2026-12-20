package com.bettercontent.bettersurvivalhud.client.physiology;

import com.bettercontent.bettersurvivalphysiology.presentation.AspectIdentity;
import com.bettercontent.bettersurvivalphysiology.presentation.NutritionTier;
import com.bettercontent.bettersurvivalphysiology.presentation.PresentationFlags;
import com.bettercontent.bettersurvivalphysiology.presentation.PresentationThresholds;
import com.bettercontent.bettersurvivalphysiology.metabolism.NutritionEffects;
import com.bettercontent.bettersurvivalphysiology.network.MetabolicSyncPacket;
import java.util.ArrayList;
import java.util.List;

/** Only food groups have levels. Paid effects can modify benefits, never unlock thresholds. */
public final class DietBenefits {
    private DietBenefits() {}

    public record GuideTier(String threshold, float value, String effect, boolean current) {}

    public static float value(MetabolicSyncPacket state, AspectIdentity aspect) {
        return switch (aspect) {
            case POWER -> state.proteins();
            case MOTION -> state.fruits();
            case ENDURANCE -> state.grains();
            case RENEWAL -> state.vegetables();
            case CONTROL -> state.dairy();
        };
    }

    public static String current(AspectIdentity aspect, MetabolicSyncPacket state) {
        double n = value(state, aspect), sugar = state.sugar();
        return switch (aspect) {
            case POWER -> String.format("Melee +%.1f%%; correct-tool mining +%.1f%%",
                    100 * NutritionEffects.meleeDamage(n, sugar), 100 * NutritionEffects.miningSpeed(n, sugar));
            case MOTION -> String.format("Move/swim +%.1f%%", 100 * NutritionEffects.movementSpeed(n, sugar));
            case ENDURANCE -> String.format("Resource costs -%.1f%%", 100 * NutritionEffects.resourceSavings(n, sugar));
            case RENEWAL -> String.format("Harmful effects fade ×%.2f faster", 1 + NutritionEffects.harmfulExpiryBonus(n, sugar));
            case CONTROL -> n < .8 ? "Cleanse unlocks at 80%" : PresentationFlags.has(state.flags(), PresentationFlags.RENEWAL_READY)
                    ? "Cleanse ready" : "Cleanse on cooldown";
        };
    }

    public static String effect(AspectIdentity aspect, NutritionTier tier) {
        return switch (aspect) {
            case POWER -> "Melee damage up to +40%; correct-tool mining up to +100%; charged strike at 40%, cleave at 80%";
            case MOTION -> "Move/swim up to +25%; safer falls at 20%, leap at 80%";
            case ENDURANCE -> "Resource savings up to 50% (85% amplified cap), Deep Reserve at 80%";
            case RENEWAL -> "Harmful-effect expiry up to 2×; meal recovery at 40%";
            case CONTROL -> "Cleanse one timed harmful effect at 80%";
        };
    }

    public static String preparedPromise(AspectIdentity aspect) { return effect(aspect, NutritionTier.SECOND); }

    public static List<GuideTier> guide(AspectIdentity aspect, MetabolicSyncPacket state) {
        List<GuideTier> result = new ArrayList<>();
        result.add(new GuideTier("Now", -1, current(aspect, state), true));
        switch (aspect) {
            case POWER -> {
                perk(result, state, aspect, .40f, "No attacks for 4s: charged hit +50% damage. Cooldown 12s.");
                perk(result, state, aspect, .80f, "Charged hit: 35% splash to up to 2 nearby foes.");
            }
            case MOTION -> {
                perk(result, state, aspect, .20f, "Fall damage -35% × Fruit level");
                perk(result, state, aspect, .80f, "Sprint-jump: forward leap. Cooldown 12s.");
            }
            case ENDURANCE -> perk(result, state, aspect, .80f, "Low food/thirst/stamina: 10s reserve. Cooldown 2m. Loads still cost extra.");
            case RENEWAL -> perk(result, state, aspect, .40f, "Eat: heal 1 heart. Cooldown 30s.");
            case CONTROL -> perk(result, state, aspect, .80f, "Clear 1 timed harmful effect. Cooldown 20s.");
        }
        result.add(new GuideTier("Sugar", -1, "Amplifies benefits and Alcohol penalties; increases expenditure, not unlock levels.", state.sugar() > 0));
        result.add(new GuideTier("Spice", -1, "Costs health on intake; temporarily boosts mining and movement.", state.spice() > 0));
        result.add(new GuideTier("Alcohol", -1, state.alcohol() >= 1 || PresentationFlags.has(state.flags(), PresentationFlags.CONTROL_BLACKOUT)
                ? "Blackout: no actions or movement. Clears at 85%."
                : "Optional: up to 30% protection; impairment above 30%, blackout at 100%.", state.alcohol() > 0));
        return List.copyOf(result);
    }

    public static double activePerkFloor(AspectIdentity aspect, double value) {
        return PresentationThresholds.activePerkFloor(aspect, value);
    }

    private static void perk(List<GuideTier> result, MetabolicSyncPacket state, AspectIdentity aspect, float threshold, String effect) {
        result.add(new GuideTier(Math.round(threshold * 100) + "%", threshold, effect,
                value(state, aspect) >= threshold));
    }
}
