package ru.swemhm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraftforge.fml.loading.FMLPaths;
import ru.swemhm.core.Importer;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

public final class Catalog {
    private static final String PACK = "swem_horse_manager";
    public static final List<String> MESSAGES = new ArrayList<>();

    public static Path zipDir() {
        return FMLPaths.CONFIGDIR.get().resolve("swem_horse_manager").resolve("breeds");
    }

    /** Импортирует архивы, включает созданный ресурспак и перезагружает ресурсы. */
    public static void refresh(Runnable done) {
        Minecraft mc = Minecraft.getInstance();
        MESSAGES.clear();
        try {
            Importer.Report r = Importer.rebuild(zipDir(), FMLPaths.GAMEDIR.get().resolve("resourcepacks").resolve(PACK));
            MESSAGES.add("Архивов: " + r.archives + ", окрасов: " + r.textures);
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
        List<ResourceLocation> list = new ArrayList<>(Minecraft.getInstance().getResourceManager()
                .listResources(breed, name -> name.endsWith(".png") && !name.endsWith("_wings.png")));
        list.removeIf(r -> !r.getPath().startsWith(breed + "/") || r.getPath().indexOf('/', breed.length() + 1) >= 0);
        Collections.sort(list);
        return list;
    }

    private Catalog() {}
}
