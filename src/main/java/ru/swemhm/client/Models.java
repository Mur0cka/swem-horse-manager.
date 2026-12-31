package ru.swemhm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/** Подбирает свою модель по пути окраса, который Addendum уже синхронизирует и сохраняет. */
public final class Models {
    private static final Map<String, Boolean> EXISTS = new HashMap<>();

    public static ResourceLocation override(Object horse) {
        if (!(horse instanceof LivingEntity living) || living.isBaby()) return null;
        try {
            Object value = horse.getClass().getMethod("getTextureLocation").invoke(horse);
            if (!(value instanceof ResourceLocation coat) || !coat.getNamespace().equals("swemhm")) return null;
            String[] parts = coat.getPath().split("/");
            if (parts.length != 3 || !parts[0].equals("custom")) return null;
            ResourceLocation geo = new ResourceLocation("swemhm", "geo/custom/" + parts[1] + ".geo.json");
            // Без файла у клиента остаётся обычная модель.
            return EXISTS.computeIfAbsent(parts[1], id -> Minecraft.getInstance().getResourceManager().hasResource(geo)) ? geo : null;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    public static void clear() {
        EXISTS.clear();
    }

    private Models() {}
}
