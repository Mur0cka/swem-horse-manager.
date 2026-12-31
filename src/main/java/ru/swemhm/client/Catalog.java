package ru.swemhm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraftforge.fml.loading.FMLPaths;
import ru.swemhm.Steeds;
import ru.swemhm.core.Breeds;
import ru.swemhm.core.Importer;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class Catalog {
    private static final String PACK = "swem_horse_manager";
    public static final List<String> MESSAGES = new ArrayList<>();

    public static Path zipDir() {
        return FMLPaths.CONFIGDIR.get().resolve("swem_horse_manager").resolve("breeds");
    }

    private static Path packDir() {
        return FMLPaths.GAMEDIR.get().resolve("resourcepacks").resolve(PACK);
    }

    /** Все породы: сначала Addendum, затем свои (ключ custom/имя). */
    public static Map<String, String> breeds() {
        Map<String, String> all = new LinkedHashMap<>();
        all.put(Steeds.SWEM, "Обычная SWEM");
        all.putAll(Breeds.NAMES);
        Properties custom = new Properties();
        try (Reader in = Files.newBufferedReader(packDir().resolve("breeds.properties"), StandardCharsets.UTF_8)) {
            custom.load(in);
        } catch (IOException ignored) {
            // Своих пород ещё нет.
        }
        new TreeSet<>(custom.stringPropertyNames()).forEach(id -> all.put("custom/" + id, "* " + custom.getProperty(id)));
        return all;
    }

    /** Импортирует архивы, включает созданный ресурспак и перезагружает ресурсы. */
    public static void refresh(Runnable done) {
        Minecraft mc = Minecraft.getInstance();
        MESSAGES.clear();
        try {
            Importer.Report r = Importer.rebuild(zipDir(), packDir(), ModelCheck::check);
            Models.clear();
            MESSAGES.add("Архивов: " + r.archives + ", окрасов: " + r.textures + ", своих пород: " + r.breeds);
            MESSAGES.addAll(r.messages);
        } catch (IOException e) {
            MESSAGES.add("Ошибка импорта: " + e.getMessage());
            return;
        }
        PackRepository repo = mc.getResourcePackRepository();
        repo.reload();
        String id = "file/" + PACK;
        List<String> selected = new ArrayList<>(repo.getSelectedIds());
        if (!selected.contains(id)) selected.add(id);
        repo.setSelected(selected);
        if (!mc.options.resourcePacks.contains(id)) {
            mc.options.resourcePacks.add(id);
            mc.options.save();
        }
        mc.reloadResourcePacks().thenRun(() -> mc.execute(done));
    }

    public static List<ResourceLocation> coats(String breed) {
        if (breed.equals(Steeds.SWEM)) return Steeds.swemCoats();
        List<ResourceLocation> list = new ArrayList<>(Minecraft.getInstance().getResourceManager()
                .listResources(breed, name -> name.endsWith(".png") && !name.endsWith("_wings.png")));
        list.removeIf(r -> !r.getPath().startsWith(breed + "/") || r.getPath().indexOf('/', breed.length() + 1) >= 0);
        Collections.sort(list);
        return list;
    }

    private Catalog() {}
}
