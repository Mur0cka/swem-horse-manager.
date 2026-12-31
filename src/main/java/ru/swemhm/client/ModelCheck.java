package ru.swemhm.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** Отсеивает модели, на которых упал бы GeckoLib или не работали бы анимации SWEM. */
public final class ModelCheck {
    private static final String[] REQUIRED = {"Main", "Body", "Neck", "FrontLeft", "FrontRight", "BackLeft", "BackRight"};

    public static String check(byte[] data) {
        try {
            JsonObject root = JsonParser.parseString(new String(data, StandardCharsets.UTF_8).replace("\uFEFF", "")).getAsJsonObject();
            if (!root.get("format_version").getAsString().equals("1.12.0")) return "нужен format_version 1.12.0";
            JsonObject geometry = root.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            JsonObject description = geometry.getAsJsonObject("description");
            if (description.get("texture_width").getAsInt() <= 0 || description.get("texture_height").getAsInt() <= 0)
                return "не задан размер текстуры";
            Map<String, String> parents = new HashMap<>();
            for (JsonElement element : geometry.getAsJsonArray("bones")) {
                JsonObject bone = element.getAsJsonObject();
                String name = bone.get("name").getAsString();
                if (parents.containsKey(name)) return "повторяется кость " + name;
                parents.put(name, bone.has("parent") ? bone.get("parent").getAsString() : null);
                if (!bone.has("cubes")) continue;
                for (JsonElement cube : bone.getAsJsonArray("cubes")) {
                    JsonObject c = cube.getAsJsonObject();
                    if (c.getAsJsonArray("origin").size() != 3 || c.getAsJsonArray("size").size() != 3 || !c.has("uv"))
                        return "повреждён куб в кости " + name;
                }
            }
            for (String name : REQUIRED) if (!parents.containsKey(name)) return "нет кости " + name;
            for (String start : parents.keySet()) {
                int depth = 0;
                for (String p = parents.get(start); p != null; p = parents.get(p))
                    if (!parents.containsKey(p) || ++depth > parents.size()) return "неверный родитель у кости " + start;
            }
            return null;
        } catch (RuntimeException e) {
            return "файл повреждён";
        }
    }

    private ModelCheck() {}
}
