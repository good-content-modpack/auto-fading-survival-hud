package com.goodcontent.autofadingsurvivalhud.client;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class PhysiologyOwnershipTest {
    @Test void onlyHudRegistersNutritionClientSubscribers() throws Exception {
        var root = Path.of("src/main/java/com/goodcontent/autofadingsurvivalhud");
        String startup = Files.readString(root.resolve("DynamicSurvivalHud.java"));
        String render = Files.readString(root.resolve("client/physiology/ClientSalienceEvents.java"));
        String route = Files.readString(root.resolve("client/physiology/DietScreenEvents.java"));
        assertTrue(startup.contains("ModList.get().isLoaded(\"nutrition_and_metabolism\")"));
        assertTrue(startup.contains("FMLEnvironment.dist.isClient()"));
        assertTrue(startup.contains("EVENT_BUS.register(\n                    com.goodcontent.autofadingsurvivalhud.client.physiology.ClientSalienceEvents.class)"));
        assertTrue(render.contains("NutritionHud.entries(state)"));
        assertTrue(render.contains("FoodNutrients.entries(gains"));
        assertTrue(route.contains("ScreenEvent.Opening"));
        assertTrue(route.contains("new InventoryScreen("));
        assertFalse(Files.exists(Path.of("../diet-nutrition-and-metabolism/src/main/java/com/goodcontent/nutritionandmetabolism/client/ClientSalienceEvents.java")));
        assertFalse(Files.exists(Path.of("../diet-nutrition-and-metabolism/src/main/java/com/goodcontent/nutritionandmetabolism/client/DietScreenEvents.java")));
    }
}
