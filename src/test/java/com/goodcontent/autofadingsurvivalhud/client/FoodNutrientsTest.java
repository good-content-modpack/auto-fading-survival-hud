package com.goodcontent.autofadingsurvivalhud.client;

import com.goodcontent.autofadingsurvivalhud.client.physiology.FoodNutrients;
import com.goodcontent.nutritionandmetabolism.presentation.AspectIdentity;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FoodNutrientsTest {
    @Test
    void nativeGainsUsePackNamesAndStableHorizontalOrder() {
        var entries = FoodNutrients.entries(Map.of("diet:proteins", .025, "fruits", .1), false);
        assertEquals(List.of("Protein", "Fruit"), entries.stream().map(entry -> entry.aspect().displayName).toList());
        assertEquals(List.of("+2.5%", "+10%"), entries.stream().map(FoodNutrients.Entry::percentage).toList());
    }

    @Test
    void allPackNamesMatchDietLabelsAndKeepNativeGroupIdentities() throws Exception {
        var labels = List.of("Protein", "Fruit", "Grains", "Vegetables", "Dairy");
        var groups = List.of("proteins", "fruits", "grains", "vegetables", "dairy");
        var aspects = AspectIdentity.values();
        var language = JsonParser.parseString(Files.readString(
                Path.of("../diet-nutrition-and-metabolism/src/main/resources/assets/diet/lang/en_us.json"))).getAsJsonObject();
        assertEquals(labels, java.util.Arrays.stream(aspects).map(aspect -> aspect.displayName).toList());
        for (int index = 0; index < aspects.length; index++) {
            var aspect = aspects[index];
            String group = groups.get(index);
            assertEquals(new int[]{0, 3, 5, 4, 7}[index], aspect.icon);
            assertEquals(group, aspect.representative);
            assertSame(aspect, AspectIdentity.fromGroupName(group));
            assertSame(aspect, AspectIdentity.fromGroupName("diet:" + group));
            assertEquals(labels.get(index), language.get("groups.diet." + group + ".name").getAsString());
        }
    }

    @Test
    void allFiveNativeServingGainsKeepTheirValuesAndOrder() {
        var entries = FoodNutrients.entries(Map.of("proteins", .01, "fruits", .02,
                "grains", .03, "vegetables", .04, "dairy", .05), false);
        assertEquals(List.of(AspectIdentity.values()), entries.stream().map(FoodNutrients.Entry::aspect).toList());
        assertEquals(List.of("+1%", "+2%", "+3%", "+4%", "+5%"),
                entries.stream().map(FoodNutrients.Entry::percentage).toList());
    }

    @Test
    void canonicalGainsOutrankOldMirrorScalarsInsteadOfDoubleCounting() {
        var entries = FoodNutrients.entries(Map.of("fruits", .01, "dairy", .02, "alcohol", .15, "sugar", .34), false);
        assertEquals(List.of("+1%", "+2%"), entries.stream().map(FoodNutrients.Entry::percentage).toList());
        assertTrue(FoodNutrients.entries(Map.of("sugars", .1, "spice", .1, "carbs", .1), false).isEmpty());
    }

    @Test
    void milkMatchesTheNativeConsumptionAward() {
        var entries = FoodNutrients.entries(Map.of("dairy", .06), true);
        assertEquals(List.of(AspectIdentity.CONTROL),
                entries.stream().map(FoodNutrients.Entry::aspect).toList());
        assertEquals(List.of("+6%"), entries.stream().map(FoodNutrients.Entry::percentage).toList());
    }

    @Test
    void zeroInvalidAndUnknownGainsAreOmittedButTracesRemainVisible() {
        var entries = FoodNutrients.entries(Map.of("proteins", 0.00001, "grains", 0.0,
                "fruits", -1.0, "dairy", Double.NaN, "fats", Double.POSITIVE_INFINITY, "unknown", .5), false);
        assertEquals(1, entries.size());
        assertEquals("+<0.1%", entries.get(0).percentage());
    }

    @Test
    void sourceMirrorNeverBecomesASecondCarbBarOrTooltipAward() {
        for (double fruit : new double[]{.04, .001}) {
            var source = Map.of("fruits", fruit, "sugars", .5);
            var entries = FoodNutrients.entries(source, false);
            assertEquals(1, entries.size(), "Exactly one native Fruit bar");
            assertEquals(fruit, entries.get(0).gain(), 1e-12);
        }
    }

    @Test
    void pinnedDietStillOwnsTheNarrowReplacedMethodAndCalculatesPercentageGains() throws Exception {
        Path jar = Path.of(System.getProperty("salience.nativeDiet"));
        assertEquals("2e3b631cd9773996c7eaefe3c1cd086045b9b9a193a8e4ab29cc8e64d937e5bd",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar))));
        Path output = Files.createTempDirectory(Path.of("build"), "native-food-tooltip-").resolve("DietClientEvents.javap.txt");
        Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "javap").toString(),
                "-p", "-c", "-classpath", jar.toString(), "com.illusivesoulworks.diet.client.DietClientEvents")
                .redirectErrorStream(true).redirectOutput(output.toFile()).start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "native javap timed out: " + output);
            assertEquals(0, process.exitValue());
            String bytecode = Files.readString(output);
            assertTrue(bytecode.contains("public static void renderItemTooltip(net.minecraft.world.entity.player.Player, net.minecraft.world.item.ItemStack, java.util.List<net.minecraft.network.chat.Component>);"));
            int start = bytecode.indexOf("public static void renderItemTooltip(");
            String method = bytecode.substring(start, bytecode.indexOf("private static java.lang.Boolean lambda$renderItemTooltip", start));
            assertTrue(method.contains("DietApi.get:"));
            assertTrue(method.contains("IDietResult.get:"));
            assertTrue(method.contains("float 100.0f"));
            assertTrue(method.contains("String tooltip.diet.eaten"));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
                assertTrue(process.waitFor(10, TimeUnit.SECONDS), "javap cleanup failed");
            }
        }
    }

    @Test
    void tooltipKeepsGraphicalBadgesWithoutGlyphsOrBenefitProse() throws Exception {
        Path root = Path.of("../diet-nutrition-and-metabolism/src/main");
        String client = Files.readString(Path.of("src/main/java/com/goodcontent/autofadingsurvivalhud/client/physiology/ClientSalienceEvents.java"));
        assertTrue(client.contains("identity.badge()"));
        assertTrue(client.contains("withFont(ASPECT_FONT)"));
        assertTrue(client.contains("entry.percentage()"));
        assertFalse(client.contains("Nourishes:"));
        assertTrue(client.contains("MutableComponent line = Component.empty();"));
        String paddedRow = "event.getToolTip().add(Component.empty());\n        event.getToolTip().add(line);";
        assertTrue(client.contains(paddedRow), "Nutrition badges need a blank line above their oversized icons");
        assertTrue(client.indexOf("if (entries.isEmpty() && gains.entrySet().stream().noneMatch") < client.indexOf(paddedRow),
                "Tooltips without nutrition entries must not gain a blank line");
        assertFalse(client.contains("identity.glyph"));
        assertFalse(client.contains("preparedPromise"));
        assertFalse(client.contains("See Diet for all effects"));
        String mixin = Files.readString(root.resolve("java/com/goodcontent/nutritionandmetabolism/mixin/DietFoodTooltipMixin.java"));
        assertTrue(mixin.contains("method = \"renderItemTooltip\""));
        assertTrue(mixin.contains("ci.cancel()"));
        assertTrue(Files.readString(root.resolve("resources/nutrition_and_metabolism.mixins.json")).contains("DietFoodTooltipMixin"));
    }
}
