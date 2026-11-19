package com.toin.piratesableseas.hull;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullRepairAssetsTest {
    @Test void punctureHasAnOpaqueDarkHoleAndTransparentOuterCorners() throws Exception {
        var img = ImageIO.read(Path.of("src/main/resources/assets/sableseas/textures/environment/hull_puncture_v1.png").toFile());
        assertTrue(img.getColorModel().hasAlpha());
        for (int x : new int[]{0, img.getWidth() - 1}) for (int y : new int[]{0, img.getHeight() - 1}) assertEquals(0, img.getRGB(x, y) >>> 24);
        int centre = img.getRGB(img.getWidth() / 2, img.getHeight() / 2);
        assertTrue((centre >>> 24) > 200); assertTrue((centre & 255) < 70);
    }
    @Test void modelIsLegacyJavaGeometryAndRecipeAcceptsAnyWoodInADiagonal() throws Exception {
        var root = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/sableseas/models/item/repair_plank.json"))).getAsJsonObject();
        assertFalse(root.has("format_version")); assertEquals(7, root.getAsJsonArray("elements").size());
        for (var element : root.getAsJsonArray("elements")) assertTrue(element.getAsJsonObject().getAsJsonArray("to").get(2).getAsDouble() <= 0);
        var recipe = JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/sableseas/recipe/repair_plank.json"))).getAsJsonObject();
        assertEquals("minecraft:planks", recipe.getAsJsonObject("key").getAsJsonObject("P").get("tag").getAsString());
        assertEquals(" P ", recipe.getAsJsonArray("pattern").get(1).getAsString());
        assertEquals("sableseas:repair_plank", recipe.getAsJsonObject("result").get("id").getAsString());
        assertTrue(Files.size(Path.of("docs/models/repair_plank.bbmodel")) > 1000);
    }
}
