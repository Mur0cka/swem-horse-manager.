package ru.swemhm;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.*;

/** Доступ к SWEM Addendum по реестру и отражению, без зависимости при сборке. */
public final class Steeds {
    public static final String SWEM = "swem";

    /** Свои породы используют сущность тёплокровной, модель подменяется по пути окраса. */
    public static String entityFor(String breed) {
        return breed.startsWith("custom/") ? "warmblood" : breed;
    }

    public static Entity create(String breed, Level level) {
        ResourceLocation id = breed.equals(SWEM) ? new ResourceLocation("swem", "swem_horse")
                : new ResourceLocation("swemaddendum", breed);
        if (!ForgeRegistries.ENTITIES.containsKey(id)) return null;
        EntityType<?> type = ForgeRegistries.ENTITIES.getValue(id);
        return type == null ? null : type.create(level);
    }

    public static boolean setCoat(Entity entity, ResourceLocation coat) {
        if (coat.getNamespace().equals(SWEM)) return setSwemCoat(entity, coat);
        try {
            entity.getClass().getMethod("setTextureLocation", ResourceLocation.class).invoke(entity, coat);
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** Окрасы обычной лошади SWEM: перечисление SWEMCoatColor, записанное как swem:swem/имя.png. */
    public static List<ResourceLocation> swemCoats() {
        List<ResourceLocation> list = new ArrayList<>();
        try {
            Class<?> colors = Class.forName("com.alaharranhonor.swem.forge.entities.horse.coats.SWEMCoatColor");
            for (Object color : colors.getEnumConstants()) {
                String name = ((Enum<?>) color).name();
                if (!name.startsWith("FOAL_"))
                    list.add(new ResourceLocation(SWEM, SWEM + "/" + name.toLowerCase(Locale.ROOT) + ".png"));
            }
        } catch (ClassNotFoundException ignored) {
            // Другая версия SWEM: список останется пустым.
        }
        Collections.sort(list);
        return list;
    }

    private static boolean setSwemCoat(Entity entity, ResourceLocation coat) {
        String path = coat.getPath();
        if (!path.startsWith(SWEM + "/") || !path.endsWith(".png")) return false;
        String wanted = path.substring(SWEM.length() + 1, path.length() - 4);
        try {
            for (Method method : entity.getClass().getMethods()) {
                if (!method.getName().equals("setCoatColour") || method.getParameterCount() != 1) continue;
                for (Object color : method.getParameterTypes()[0].getEnumConstants()) {
                    if (((Enum<?>) color).name().equalsIgnoreCase(wanted)) {
                        method.invoke(entity, color);
                        return true;
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            return false;
        }
        return false;
    }

    private Steeds() {}
}
