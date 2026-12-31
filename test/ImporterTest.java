import ru.swemhm.core.Importer;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;

public class ImporterTest {
    static byte[] png() {
        byte[] d = new byte[32];
        byte[] h = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
        System.arraycopy(h, 0, d, 0, 8);
        d[19] = 64;
        d[23] = 64;
        return d;
    }
    static void zip(Path file, byte[] data, String... names) throws IOException {
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(file))) {
            for (String n : names) {
                z.putNextEntry(new ZipEntry(n));
                z.write(data);
                z.closeEntry();
            }
        }
    }
    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        System.out.println("OK: " + what);
    }
    public static void main(String[] args) throws Exception {
        java.util.function.Function<byte[], String> check = data -> data[0] == '{' ? null : "плохая";
        Path root = Files.createTempDirectory("hm"), in = root.resolve("zips"), pack = root.resolve("pack");
        Files.createDirectories(in);
        zip(in.resolve("My Pack.zip"), png(), "assets/x/arabian/Bay.png", "assets/x/pegasus/sky.png",
                "assets/x/pegasus/sky_wings.png", "textures/American Quarter Horse/dun.png",
                "a/steed_foal/f.png", "../../arabian/evil.png", "pack.png", "Гнедой shire.png");
        zip(in.resolve("bad_png.zip"), new byte[40], "shire/x.png");
        Files.write(in.resolve("broken.zip"), "not a zip".getBytes());
        Importer.Report r = Importer.rebuild(in, pack, check);
        r.messages.forEach(System.out::println);
        Path a = pack.resolve("assets/swemhm");
        check(Files.exists(a.resolve("arabian/my_pack__bay.png")), "окрас по папке породы");
        check(Files.exists(a.resolve("pegasus/my_pack__sky_wings.png")), "крылья пегаса");
        check(Files.exists(a.resolve("american_quarter_horse/my_pack__dun.png")), "имя породы с пробелами");
        check(Files.exists(a.resolve("steed_foal/my_pack__f.png")), "жеребята");
        check(Files.exists(a.resolve("arabian/my_pack__evil.png")) && !Files.exists(root.resolve("arabian")), "Zip Slip");
        check(Files.list(a.resolve("shire")).count() == 1, "кириллица, повреждённый PNG отклонён");
        check(r.messages.stream().anyMatch(m -> m.startsWith("broken.zip")), "повреждённый архив");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(in.resolve("Unicorn.zip")))) {
            for (String n : new String[]{"models/entity/u.geo.json", "textures/entity/White.png"}) {
                z.putNextEntry(new ZipEntry(n));
                z.write(n.endsWith("json") ? "{}".getBytes() : png());
                z.closeEntry();
            }
        }
        zip(in.resolve("Two.zip"), "{}".getBytes(), "alpha/a.geo.json", "beta/b.geo.json");
        zip(in.resolve("nope.zip"), png(), "x.geo.json", "x.png");
        Importer.Report m = Importer.rebuild(in, pack, check);
        m.messages.forEach(System.out::println);
        check(Files.exists(a.resolve("geo/custom/unicorn.geo.json")) && Files.exists(a.resolve("custom/unicorn/white.png")), "новая порода из Bedrock-пака");
        check(m.breeds == 1 && new String(Files.readAllBytes(pack.resolve("breeds.properties"))).contains("unicorn=Unicorn"), "список своих пород");
        check(!Files.exists(a.resolve("geo/custom/nope.geo.json")), "плохая модель отклонена");
        Files.delete(in.resolve("My Pack.zip"));
        Importer.rebuild(in, pack, check);
        check(!Files.exists(a.resolve("arabian")), "удаление архива убирает окрасы");
    }
}
