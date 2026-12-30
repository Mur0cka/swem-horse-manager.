package ru.swemhm.core;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipEntry;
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
        public final List<String> messages = new ArrayList<>();
    }

    public static Report rebuild(Path zipDir, Path packDir) throws IOException {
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
        for (Path zip : zips) {
            report.archives++;
            String zipName = zip.getFileName().toString();
            try {
                importZip(zip, coats, used, report);
            } catch (IOException | IllegalArgumentException e) {
                // Кириллические имена в старых ZIP бывают в CP866.
                try {
                    if (!(e instanceof IllegalArgumentException)) throw e;
                    importZip(zip, coats, used, report, Charset.forName("CP866"));
                } catch (IOException | IllegalArgumentException again) {
                    report.messages.add(zipName + ": архив повреждён (" + again.getMessage() + ")");
                }
            }
        }
        return report;
    }

    private static void importZip(Path zip, Path coats, Set<String> used, Report report) throws IOException {
        importZip(zip, coats, used, report, StandardCharsets.UTF_8);
    }

    private static void importZip(Path zip, Path coats, Set<String> used, Report report, Charset charset) throws IOException {
        String zipName = zip.getFileName().toString();
        String zipBase = zipName.substring(0, zipName.length() - 4);
        int entries = 0, found = 0, skipped = 0;
        long total = 0;
        boolean models = false;
        Map<Path, byte[]> pending = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip), charset)) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = in.getNextEntry()) != null) {
                if (++entries > MAX_ENTRIES) throw new IOException("слишком много файлов");
                String path = entry.getName().replace('\\', '/').toLowerCase(Locale.ROOT);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                int size = 0, n;
                while ((n = in.read(buffer)) > 0) {
                    size += n;
                    total += n;
                    if (size > MAX_FILE || total > MAX_TOTAL) throw new IOException("превышен лимит размера");
                    out.write(buffer, 0, n);
                }
                if (entry.isDirectory()) continue;
                if (path.endsWith(".geo.json") || path.endsWith(".animation.json")) models = true;
                String file = path.substring(path.lastIndexOf('/') + 1);
                if (!file.endsWith(".png") || file.equals("pack.png") || path.startsWith("__macosx")) continue;
                byte[] data = out.toByteArray();
                if (!isPng(data)) {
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
                pending.put(target, data);
                if (!wings) found++;
            }
        }
        if (entries == 0) throw new IOException("это не ZIP или он пуст");
        for (Map.Entry<Path, byte[]> e : pending.entrySet()) {
            Files.createDirectories(e.getKey().getParent());
            Files.write(e.getKey(), e.getValue());
        }
        report.textures += found;
        if (models) report.messages.add(zipName + ": есть своя модель или анимация, новые породы будут на этапе 2");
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
