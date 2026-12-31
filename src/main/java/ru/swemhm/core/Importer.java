package ru.swemhm.core;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipInputStream;

/**
 * Собирает ресурспак из ZIP-архивов. Имена файлов на диске строятся только из
 * очищенных строк, пути из архива не используются (защита от Zip Slip).
 */
public final class Importer {
    public static final String NAMESPACE = "swemhm";
    private static final int MAX_ENTRIES = 5000;
    private static final int MAX_FILE = 16 * 1024 * 1024;
    private static final long MAX_TOTAL = 256L * 1024 * 1024;
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};

    public static final class Report {
        public int archives;
        public int textures;
        public int breeds;
        public final List<String> messages = new ArrayList<>();
    }

    /** modelCheck возвращает причину отказа или null, если модель подходит. */
    public static Report rebuild(Path zipDir, Path packDir, Function<byte[], String> modelCheck) throws IOException {
        Report report = new Report();
        Files.createDirectories(zipDir);
        Path coats = packDir.resolve("assets").resolve(NAMESPACE);
        delete(coats);
        Files.createDirectories(coats);
        Files.write(packDir.resolve("pack.mcmeta"),
                "{\"pack\":{\"pack_format\":8,\"description\":\"SWEM Horse Manager\"}}".getBytes(StandardCharsets.UTF_8));
        List<Path> zips = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(zipDir)) {
            for (Path p : stream)
                if (p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip")) zips.add(p);
        }
        Collections.sort(zips);
        Set<String> used = new HashSet<>();
        Map<String, String> customNames = new TreeMap<>();
        for (Path zip : zips) {
            report.archives++;
            String zipName = zip.getFileName().toString();
            try {
                Map<String, byte[]> files;
                try {
                    files = read(zip, StandardCharsets.UTF_8);
                } catch (IllegalArgumentException | ZipException e) {
                    // Кириллические имена в старых ZIP бывают в CP866.
                    files = read(zip, Charset.forName("CP866"));
                }
                importFiles(zipName, files, coats, used, customNames, modelCheck, report);
            } catch (IOException | IllegalArgumentException e) {
                report.messages.add(zipName + ": архив повреждён (" + e.getMessage() + ")");
            }
        }
        Properties names = new Properties();
        names.putAll(customNames);
        try (Writer out = Files.newBufferedWriter(packDir.resolve("breeds.properties"), StandardCharsets.UTF_8)) {
            names.store(out, null);
        }
        report.breeds = customNames.size();
        return report;
    }

    /** Читает в память только PNG и модели с анимациями, с лимитами на размер. */
    private static Map<String, byte[]> read(Path zip, Charset charset) throws IOException {
        Map<String, byte[]> files = new LinkedHashMap<>();
        int entries = 0;
        long total = 0;
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip), charset)) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = in.getNextEntry()) != null) {
                if (++entries > MAX_ENTRIES) throw new IOException("слишком много файлов");
                String path = entry.getName().replace('\\', '/');
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                int size = 0, n;
                while ((n = in.read(buffer)) > 0) {
                    size += n;
                    total += n;
                    if (size > MAX_FILE || total > MAX_TOTAL) throw new IOException("превышен лимит размера");
                    out.write(buffer, 0, n);
                }
                String lower = path.toLowerCase(Locale.ROOT);
                if (!entry.isDirectory() && !lower.startsWith("__macosx")
                        && (lower.endsWith(".png") || lower.endsWith(".geo.json") || lower.endsWith(".animation.json")))
                    files.put(path, out.toByteArray());
            }
        }
        if (entries == 0) throw new IOException("это не ZIP или он пуст");
        return files;
    }

    private static void importFiles(String zipName, Map<String, byte[]> files, Path coats, Set<String> used,
            Map<String, String> customNames, Function<byte[], String> modelCheck, Report report) throws IOException {
        String zipBase = zipName.substring(0, zipName.length() - 4);
        List<String> models = new ArrayList<>();
        for (String path : files.keySet()) {
            String lower = path.toLowerCase(Locale.ROOT);
            if (lower.endsWith(".animation.json"))
                report.messages.add(zipName + ": свои анимации пока не используются");
            else if (lower.endsWith(".geo.json") && !lower.substring(lower.lastIndexOf('/') + 1).contains("foal"))
                models.add(path);
        }
        if (models.isEmpty()) importCoats(zipName, zipBase, files, coats, used, report);
        else for (String model : models) {
            String dir = model.substring(0, model.lastIndexOf('/') + 1);
            String file = model.substring(dir.length(), model.length() - ".geo.json".length());
            // Одна модель: порода называется по архиву. Несколько: по папке или файлу.
            String name = zipBase;
            long sameDir = models.stream().filter(m -> m.substring(0, m.lastIndexOf('/') + 1).equals(dir)).count();
            if (models.size() > 1) name = dir.isEmpty() || sameDir > 1 ? file : new java.io.File(dir).getName();
            String id = clean(name);
            if (customNames.containsKey(id)) {
                report.messages.add(zipName + ": порода с таким именем уже есть: " + name);
                continue;
            }
            String error = modelCheck.apply(files.get(model));
            if (error != null) {
                report.messages.add(zipName + ": модель " + file + " не подходит, " + error);
                continue;
            }
            Map<Path, byte[]> pending = new LinkedHashMap<>();
            for (Map.Entry<String, byte[]> e : files.entrySet()) {
                String path = e.getKey(), lower = path.toLowerCase(Locale.ROOT);
                if (!lower.endsWith(".png") || lower.endsWith("pack.png")) continue;
                if (models.size() > 1 && (sameDir > 1
                        ? !lower.substring(lower.lastIndexOf('/') + 1).startsWith(file.toLowerCase(Locale.ROOT))
                        : !path.startsWith(dir))) continue;
                String stem = lower.substring(lower.lastIndexOf('/') + 1, lower.length() - 4);
                if (!isPng(e.getValue())) {
                    report.messages.add(zipName + ": повреждённая картинка " + clean(stem));
                    continue;
                }
                boolean wings = stem.endsWith("_wings");
                if (wings) stem = stem.substring(0, stem.length() - 6);
                pending.put(coats.resolve("custom").resolve(id).resolve(clean(stem) + (wings ? "_wings" : "") + ".png"), e.getValue());
            }
            long count = pending.keySet().stream().filter(t -> !t.toString().endsWith("_wings.png")).count();
            if (count == 0) {
                report.messages.add(zipName + ": у модели " + file + " нет окрасов");
                continue;
            }
            pending.put(coats.resolve("geo").resolve("custom").resolve(id + ".geo.json"), files.get(model));
            write(pending);
            customNames.put(id, name);
            report.textures += count;
        }
    }

    private static void write(Map<Path, byte[]> pending) throws IOException {
        for (Map.Entry<Path, byte[]> e : pending.entrySet()) {
            Files.createDirectories(e.getKey().getParent());
            Files.write(e.getKey(), e.getValue());
        }
    }

    private static void importCoats(String zipName, String zipBase, Map<String, byte[]> files, Path coats,
            Set<String> used, Report report) throws IOException {
        int found = 0, skipped = 0;
        Map<Path, byte[]> pending = new LinkedHashMap<>();
        for (Map.Entry<String, byte[]> e : files.entrySet()) {
            String path = e.getKey().toLowerCase(Locale.ROOT);
            String file = path.substring(path.lastIndexOf('/') + 1);
            if (!file.endsWith(".png") || file.equals("pack.png")) continue;
            if (!isPng(e.getValue())) {
                report.messages.add(zipName + ": повреждённая картинка " + clean(file.replace(".png", "")));
                continue;
            }
            String breed = breedOf(path, zipBase);
            if (breed == null) {
                skipped++;
                continue;
            }
            String stem = file.substring(0, file.length() - 4);
            boolean wings = stem.endsWith("_wings");
            if (wings) stem = stem.substring(0, stem.length() - 6);
            String base = clean(zipBase) + "__" + clean(stem);
            Path target = coats.resolve(breed).resolve(base + (wings ? "_wings" : "") + ".png");
            if (!used.add(target.toString())) {
                report.messages.add(zipName + ": дубликат " + target.getFileName());
                continue;
            }
            pending.put(target, e.getValue());
            if (!wings) found++;
        }
        write(pending);
        report.textures += found;
        if (skipped > 0) report.messages.add(zipName + ": пропущено PNG без породы: " + skipped);
        if (found == 0) report.messages.add(zipName + ": окрасы не найдены");
    }

    private static boolean isPng(byte[] data) {
        if (data.length < 24) return false;
        for (int i = 0; i < PNG.length; i++) if (data[i] != PNG[i]) return false;
        int w = java.nio.ByteBuffer.wrap(data, 16, 4).getInt();
        int h = java.nio.ByteBuffer.wrap(data, 20, 4).getInt();
        return w > 0 && h > 0 && w <= 4096 && h <= 4096;
    }

    /** Порода берётся из ближайшей к файлу папки, иначе из имени файла или архива. */
    static String breedOf(String path, String zipBase) {
        String[] parts = path.split("/");
        for (int i = parts.length - 2; i >= 0; i--)
            if (parts[i].equals("steed_foal")) return "steed_foal";
        for (int i = parts.length - 2; i >= 0; i--) {
            String b = match(parts[i]);
            if (b != null) return b;
        }
        String b = match(parts[parts.length - 1]);
        return b != null ? b : match(zipBase);
    }

    private static String match(String text) {
        String s = "_" + text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_") + "_";
        for (String id : Breeds.NAMES.keySet()) if (s.contains("_" + id + "_")) return id;
        if (s.contains("_quarter_") || s.contains("_aqh_")) return "american_quarter_horse";
        return null;
    }

    /** ResourceLocation допускает только [a-z0-9._-]; для прочих символов добавляется хеш. */
    static String clean(String name) {
        String lower = name.toLowerCase(Locale.ROOT).replace(' ', '_');
        String safe = lower.replaceAll("[^a-z0-9_-]", "");
        if (!safe.equals(lower)) safe = safe + "_" + Integer.toHexString(lower.hashCode());
        return safe.length() > 60 ? safe.substring(0, 50) + "_" + Integer.toHexString(lower.hashCode()) : safe;
    }

    private static void delete(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (java.util.stream.Stream<Path> walk = Files.walk(dir)) {
            List<Path> all = new ArrayList<>();
            walk.forEach(all::add);
            Collections.reverse(all);
            for (Path p : all) Files.delete(p);
        }
    }

    private Importer() {}
}
