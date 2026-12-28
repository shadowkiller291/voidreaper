package fr.voidscythe.performance;

import com.google.gson.JsonParser;
import java.nio.file.*;
import java.net.URI;
import java.util.zip.*;

public final class PerformanceCheck {
    private static void check(boolean ok) { if(!ok)throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        var versions=JsonParser.parseString("""
            [
            {"id":"older","version_type":"release","loaders":["forge"],"game_versions":["1.20.1"],"date_published":"2025-01-01T00:00:00Z"},
            {"id":"fabric","version_type":"release","loaders":["fabric"],"game_versions":["1.20.1"],"date_published":"2026-01-01T00:00:00Z"},
            {"id":"wrong-game","version_type":"release","loaders":["forge"],"game_versions":["1.21"],"date_published":"2026-01-01T00:00:00Z"},
            {"id":"beta","version_type":"beta","loaders":["forge"],"game_versions":["1.20.1"],"date_published":"2026-01-01T00:00:00Z"},
            {"id":"latest","version_type":"release","loaders":["forge"],"game_versions":["1.20.1"],"date_published":"2025-06-01T00:00:00Z"}
            ]
            """).getAsJsonArray();
        check(PerformanceManager.str(PerformanceManager.latest(versions),"id").equals("latest"));
        check(PerformanceManager.safeFilename("mod-1.0+forge.jar"));
        for(String name:new String[]{"../evil.jar","a/evil.jar","a\\evil.jar","evil.jar.exe","CON.jar","a..b.jar","a:evil.jar"})check(!PerformanceManager.safeFilename(name));
        check(PerformanceManager.allowedUrl(URI.create("https://cdn.modrinth.com/x.jar"),"cdn.modrinth.com"));
        for(String url:new String[]{"http://cdn.modrinth.com/x.jar","https://cdn.modrinth.com.evil.test/x.jar","https://cdn.modrinth.com@evil.test/x.jar","https://cdn.modrinth.com:8443/x.jar"})
            check(!PerformanceManager.allowedUrl(URI.create(url),"cdn.modrinth.com"));
        check(PerformanceManager.satisfies("47.4.0","[47,48)"));
        check(!PerformanceManager.satisfies("48.0.0","[47,48)"));
        check(!PerformanceManager.satisfies(null,"[1,)"));
        check(!PerformanceManager.satisfies("1.0","[2,)"));
        Path root=Files.createTempDirectory("astral-test");
        try {
            check(PerformanceManager.readMode(root)==null);
            PerformanceManager.saveMode(root,PerformanceManager.Mode.OFF);
            check(PerformanceManager.readMode(root)==PerformanceManager.Mode.OFF);
            PerformanceManager.saveMode(root,PerformanceManager.Mode.AUTO);
            check(PerformanceManager.readMode(root)==PerformanceManager.Mode.AUTO);
            Path jar=root.resolve("fake.jar");
            try(ZipOutputStream zip=new ZipOutputStream(Files.newOutputStream(jar))) {
                zip.putNextEntry(new ZipEntry("META-INF/mods.toml"));
                zip.write("""
                    [[mods]]
                    modId="actualmod"
                    version="1.2.3"
                    [[dependencies.actualmod]]
                    modId="forge"
                    mandatory=true
                    versionRange="[47,48)"
                    side="BOTH"
                    """.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            var m=PerformanceManager.metadata(jar);
            check(m.versions().size()==1&&m.versions().get("actualmod").equals("1.2.3"));
            check(m.requirements().size()==1&&m.requirements().get(0).id().equals("forge"));
            check(PerformanceManager.sha512(jar).matches("[0-9a-f]{128}"));
            // OFF must never make a network request or install any files.
            PerformanceManager.saveMode(root,PerformanceManager.Mode.OFF);
            Path mods=root.resolve("mods");
            var result=new PerformanceManager(mods,root,java.util.Map.of()).install(s->{});
            try(var paths=Files.list(mods)) { check(result.installed()==0&&paths.findAny().isEmpty()); }
        } finally {
            try(var paths=Files.walk(root)) {
                for(Path p:paths.sorted(java.util.Comparator.reverseOrder()).toList())Files.deleteIfExists(p);
            }
        }
        System.out.println("Astral performance: compatibility, URL, filenames, Forge dependencies, hashes and opt-out OK");
    }
}
