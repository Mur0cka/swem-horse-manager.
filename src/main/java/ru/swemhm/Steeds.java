package ru.swemhm;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/** Доступ к SWEM Addendum по реестру и отражению, без зависимости при сборке. */
public final class Steeds {
    /** Свои породы используют сущность тёплокровной, модель подменяется по пути окраса. */
    public static String entityFor(String breed) {
        return breed.startsWith("custom/") ? "warmblood" : breed;
    }

    public static Entity create(String breed, Level level) {
        ResourceLocation id = new ResourceLocation("swemaddendum", breed);
        if (!ForgeRegistries.ENTITIES.containsKey(id)) return null;
        EntityType<?> type = ForgeRegistries.ENTITIES.getValue(id);
        return type == null ? null : type.create(level);
    }

    public static boolean setCoat(Entity entity, ResourceLocation coat) {
        try {
            entity.getClass().getMethod("setTextureLocation", ResourceLocation.class).invoke(entity, coat);
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private Steeds() {}
}
