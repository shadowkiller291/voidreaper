package fr.voidscythe.performance;

import com.google.gson.*;
import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.apache.maven.artifact.versioning.VersionRange;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Instant;
import java.util.*;
import java.util.function.Consumer;
import java.util.regex.*;
import java.util.zip.ZipFile;

/** Client-side, opt-in installer. No mod loading, replacement or updates of existing files. */
public final class PerformanceManager {
    public enum Mode { AUTO, MANUAL, OFF }
    record Target(String slug, String name, List<String> ids) {}
    static final List<Target> TARGETS = List.of(
        new Target("modernfix", "ModernFix", List.of("modernfix")),
        new Target("entityculling", "Entity Culling", List.of("entityculling")),
        new Target("ferrite-core", "FerriteCore", List.of("ferritecore")),
        new Target("radium", "Radium", List.of("radium","canary","lithium")),
        new Target("particle-core", "Particle Core", List.of("particle_core","particlecore")),
        new Target("badoptimizations", "BadOptimizations", List.of("badoptimizations")),
        new Target("servercore", "ServerCore", List.of("servercore")),
        new Target("spark", "spark", List.of("spark"))
    );
    static final String GAME = "1.20.1";
    static final String API = "https://api.modrinth.com/v2/";
    static final String FILTER = "?loaders=%5B%22forge%22%5D&game_versions=%5B%221.20.1%22%5D&include_changelog=false";
    static final long FILE_LIMIT = 64L * 1024 * 1024, TOTAL_LIMIT = 256L * 1024 * 1024;
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,100}");
    private static final Pattern FILE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._+() -]{0,180}\\.jar");
    // The Forge TOML parser avoids confusing dependency IDs with declared mod IDs.
    private final Path mods, config;
    private final Map<String,String> loaded;
    private final Map<String, JsonObject> projects = new HashMap<>();
    private final Map<String, Path> installed = new HashMap<>();
    private final Map<String,String> versions = new HashMap<>();
    private final Set<String> installedProjects = new HashSet<>();
    private long downloaded;
    private int requests;

    public PerformanceManager(Path mods, Path config, Map<String,String> loaded) {
        this.mods = mods; this.config = config; this.loaded = Map.copyOf(loaded);
    }
    public static Mode readMode(Path config) {
        try { return Mode.valueOf(Files.readString(config.resolve("mode.txt")).trim()); }
        catch (IOException | IllegalArgumentException e) { return null; }
    }
    public static void saveMode(Path config, Mode mode) throws IOException {
        Files.createDirectories(config);
        Path temp = Files.createTempFile(config, "mode-", ".tmp");
        try {
            Files.writeString(temp, mode.name());
            Files.move(temp, config.resolve("mode.txt"), StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    public record Result(int installed, List<String> lines) {}
    record Candidate(String project, String version, String filename, Path file, Set<String> modIds) {}
    static String str(JsonObject o, String k) {
        JsonElement v = o.get(k);
        return v == null || v.isJsonNull() ? "" : v.getAsString();
    }
    static JsonArray array(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonArray() ? o.getAsJsonArray(k) : new JsonArray();
    }
    static boolean has(JsonArray a, String s) {
        for (JsonElement e : a) if (s.equals(e.getAsString())) return true;
        return false;
    }
    static boolean compatible(JsonObject v) {
        return "release".equals(str(v,"version_type")) && has(array(v,"loaders"),"forge")
            && has(array(v,"game_versions"), GAME);
    }
    static JsonObject latest(JsonArray versions) {
        return java.util.stream.StreamSupport.stream(versions.spliterator(), false)
            .map(JsonElement::getAsJsonObject).filter(PerformanceManager::compatible)
            .filter(v -> "listed".equals(str(v,"status")) || str(v,"status").isEmpty())
            .max(Comparator.comparing(v -> Instant.parse(str(v,"date_published")))).orElse(null);
    }
    static boolean safeFilename(String name) {
        return FILE.matcher(name).matches() && !name.contains("..")
            && !name.matches("(?i)^(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\\..*)?$");
    }
    static boolean allowedUrl(URI uri, String host) {
        return "https".equals(uri.getScheme()) && host.equals(uri.getHost())
            && uri.getPort() == -1 && uri.getUserInfo() == null && uri.getFragment() == null;
    }
    static String normalize(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]",""); }
    record Requirement(String owner, String id, String range) {}
    record Metadata(Map<String,String> versions, List<Requirement> requirements) {}
    static Metadata metadata(Path path) throws IOException {
        Map<String,String> ids=new HashMap<>();
        List<Requirement> requirements=new ArrayList<>();
        try (ZipFile zip=new ZipFile(path.toFile())) {
            var entry=zip.getEntry("META-INF/mods.toml");
            if(entry==null) return new Metadata(ids,requirements);
            String toml;
            try(InputStream in=zip.getInputStream(entry)) {
                byte[] bytes=in.readNBytes(262145);
                if(bytes.length>262144) throw new IOException("mods.toml trop volumineux");
                toml=new String(bytes,StandardCharsets.UTF_8);
            }
            Config metadata;
            try { metadata=new TomlParser().parse(new StringReader(toml)); }
            catch(RuntimeException e) { throw new IOException("mods.toml invalide",e); }
            List<? extends Config> mods=metadata.get("mods");
            if(mods==null) return new Metadata(ids,requirements);
            String manifestVersion="";
            var manifest=zip.getEntry("META-INF/MANIFEST.MF");
            if(manifest!=null) try(InputStream in=zip.getInputStream(manifest)) {
                byte[] bytes=in.readNBytes(65537);
                if(bytes.length>65536)throw new IOException("manifest trop volumineux");
                manifestVersion=Objects.toString(new java.util.jar.Manifest(new ByteArrayInputStream(bytes))
                    .getMainAttributes().getValue("Implementation-Version"),"");
            }
            for(Config mod:mods) {
                String id=mod.get("modId");
                if(id==null||!id.matches("[a-z][a-z0-9_]{1,63}"))throw new IOException("modId invalide");
                String version=Objects.toString(mod.get("version"),"");
                if(version.equals("${file.jarVersion}"))version=manifestVersion;
                ids.put(id,version);
                List<? extends Config> deps=metadata.get(List.of("dependencies",id));
                if(deps==null)continue;
                for(Config dep:deps) {
                    if(!Boolean.TRUE.equals(dep.get("mandatory")))continue;
                    String target=dep.get("modId");
                    if(target==null||target.isBlank())throw new IOException("dépendance Forge invalide");
                    // Include server dependencies for the integrated server, too.
                    requirements.add(new Requirement(id,target,Objects.toString(dep.get("versionRange"),"")));
                }
            }
        }
        return new Metadata(ids,requirements);
    }
    static Set<String> jarIds(Path path) throws IOException { return metadata(path).versions.keySet(); }
    static boolean satisfies(String actual,String range) {
        if(actual==null)return false;
        if(range.isBlank()||range.equals("(,)"))return true;
        if(actual.isBlank()||actual.contains("${"))return false;
        try {
            var constraint=VersionRange.createFromVersionSpec(range);
            if(!constraint.hasRestrictions())return actual.equals(range);
            return constraint.containsVersion(new DefaultArtifactVersion(actual));
        } catch(Exception e) { return false; }
    }
    private void scan() throws IOException {
        installed.clear(); versions.clear(); versions.putAll(loaded);
        for(String id:loaded.keySet())installed.put(id,null);
        Files.createDirectories(mods);
        if(!Files.isDirectory(mods)||Files.isSymbolicLink(mods))throw new IOException("dossier mods non standard");
        try(var files=Files.list(mods)) {
            for(Path jar:files.filter(p->p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")).toList()) {
                if(Files.isSymbolicLink(jar))throw new IOException("lien symbolique dans mods");
                for(var entry:metadata(jar).versions.entrySet()) {
                    installed.put(entry.getKey(),jar);
                    if(!versions.containsKey(entry.getKey()))versions.put(entry.getKey(),entry.getValue());
                }
            }
        }
    }
    private boolean existing(Target t) { return t.ids.stream().anyMatch(installed::containsKey); }
    private boolean existingProject(JsonObject project, List<Candidate> plan) {
        String pid = str(project,"id"), slug = str(project,"slug");
        if (installedProjects.contains(pid) || plan.stream().anyMatch(c -> c.project.equals(pid))) return true;
        if (installed.keySet().stream().anyMatch(id -> normalize(id).equals(normalize(slug)))) return true;
        return TARGETS.stream().anyMatch(t -> t.slug.equals(slug) && existing(t));
    }
    private static String key(String s) throws IOException {
        if (!ID.matcher(s).matches()) throw new IOException("identifiant invalide");
        return s;
    }
    private HttpURLConnection connect(URI uri, String host) throws IOException {
        if (!allowedUrl(uri, host) || ++requests > 100) throw new IOException("URL ou limite réseau invalide");
        HttpURLConnection c = (HttpURLConnection)uri.toURL().openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(8000);
        c.setReadTimeout(12000);
        c.setRequestProperty("User-Agent","shadowkiller291/AstralParadox-Performance/1.2.6 (github.com/shadowkiller291/voidreaper)");
        if (c.getResponseCode() != 200) {
            int code = c.getResponseCode();
            c.disconnect(); throw new IOException("HTTP " + code);
        }
        return c;
    }
    private JsonElement json(String endpoint) throws IOException {
        HttpURLConnection c = connect(URI.create(API+endpoint), "api.modrinth.com");
        try (InputStream in = c.getInputStream()) {
            byte[] data = in.readNBytes(8*1024*1024+1);
            if (data.length > 8*1024*1024) throw new IOException("réponse trop volumineuse");
            return JsonParser.parseString(new String(data, StandardCharsets.UTF_8));
        } finally { c.disconnect(); }
    }
    private JsonObject project(String slug) throws IOException {
        if (projects.containsKey(slug)) return projects.get(slug);
        JsonObject p = json("project/"+key(slug)).getAsJsonObject();
        if (!"mod".equals(str(p,"project_type")) || str(p,"id").isEmpty()) throw new IOException("projet non mod");
        if (!slug.equals(str(p,"id")) && !slug.equalsIgnoreCase(str(p,"slug"))) throw new IOException("projet inattendu");
        projects.put(slug,p); projects.put(str(p,"id"),p); projects.put(str(p,"slug"),p);
        return p;
    }
    private static JsonObject primary(JsonObject version) throws IOException {
        JsonArray files = array(version,"files");
        List<JsonObject> jars = new ArrayList<>();
        for (JsonElement e:files) {
            JsonObject f=e.getAsJsonObject();
            if (safeFilename(str(f,"filename"))) jars.add(f);
        }
        var primary = jars.stream().filter(f->f.has("primary")&&f.get("primary").getAsBoolean()).toList();
        if (primary.size()==1) return primary.get(0);
        if (jars.size()==1) return jars.get(0);
        throw new IOException("fichier Forge ambigu");
    }
    static String sha512(Path file) throws IOException {
        try {
            MessageDigest hash=MessageDigest.getInstance("SHA-512");
            try (InputStream in=Files.newInputStream(file)) {
                byte[] buf=new byte[32768]; int n;
                while ((n=in.read(buf))!=-1) hash.update(buf,0,n);
            }
            return HexFormat.of().formatHex(hash.digest());
        } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
    }
    private Path download(JsonObject file, Path stage) throws IOException {
        String name=str(file,"filename"), hash=str(file.getAsJsonObject("hashes"),"sha512");
        long size=file.get("size").getAsLong();
        if (!safeFilename(name) || !hash.matches("[0-9a-fA-F]{128}") || size<=0 || size>FILE_LIMIT || downloaded+size>TOTAL_LIMIT)
            throw new IOException("métadonnées de fichier invalides");
        Path temp=Files.createTempFile(stage,"mod-",".jar");
        HttpURLConnection c=connect(URI.create(str(file,"url")), "cdn.modrinth.com");
        try (InputStream in=c.getInputStream(); OutputStream out=Files.newOutputStream(temp)) {
            byte[] buf=new byte[32768]; long count=0; int n;
            while ((n=in.read(buf))!=-1) {
                count+=n; downloaded+=n;
                if(count>size||downloaded>TOTAL_LIMIT) throw new IOException("taille inattendue");
                out.write(buf,0,n);
            }
            if(count!=size) throw new IOException("téléchargement incomplet");
        } finally { c.disconnect(); }
        if (!hash.equalsIgnoreCase(sha512(temp))) throw new IOException("SHA-512 incorrect");
        return temp;
    }
    private void resolve(String projectKey, String pinned, Path stage, List<Candidate> plan,
                         Set<String> visiting, int depth) throws IOException {
        if (depth>5 || plan.size()>16) throw new IOException("trop de dépendances");
        JsonObject p=project(projectKey);
        String pid=str(p,"id");
        if ("unsupported".equals(str(p,"client_side"))) throw new IOException("mod serveur uniquement");
        for (Candidate c:plan) if (c.project.equals(pid)) {
            if (!pinned.isEmpty()&&!pinned.equals(c.version)) throw new IOException("versions de dépendance incompatibles");
            return;
        }
        if (pinned.isEmpty() && existingProject(p,plan)) return;
        if (!visiting.add(pid)) throw new IOException("dépendance circulaire");
        try {
            JsonObject v=pinned.isEmpty()?latest(json("project/"+key(pid)+"/version"+FILTER).getAsJsonArray())
                :json("version/"+key(pinned)).getAsJsonObject();
            if (v==null||!compatible(v)||!pid.equals(str(v,"project_id"))||
                (!pinned.isEmpty()&&!pinned.equals(str(v,"id")))) throw new IOException("aucune version stable Forge "+GAME);
            for (JsonElement e:array(v,"dependencies")) {
                JsonObject d=e.getAsJsonObject();
                String type=str(d,"dependency_type"), dep=str(d,"project_id"), version=str(d,"version_id");
                if (!type.equals("required")&&!type.equals("incompatible")) continue;
                if (dep.isEmpty()&&!version.isEmpty()) dep=str(json("version/"+key(version)).getAsJsonObject(),"project_id");
                if (dep.isEmpty()) throw new IOException("dépendance externe non vérifiable");
                if (type.equals("incompatible")) {
                    if (existingProject(project(dep),plan)) throw new IOException("conflit déclaré avec "+str(project(dep),"slug"));
                } else resolve(dep,version,stage,plan,visiting,depth+1);
            }
            JsonObject f=primary(v);
            Path temp=download(f,stage);
            Set<String> ids=jarIds(temp);
            if(ids.isEmpty())throw new IOException("JAR sans identifiant Forge vérifiable");
            for (String id:ids) if(installed.containsKey(id)) {
                Path old=installed.get(id);
                if (ids.stream().allMatch(installed::containsKey) && (pinned.isEmpty() ||
                        (old!=null && sha512(old).equalsIgnoreCase(str(f.getAsJsonObject("hashes"),"sha512"))))) return;
                throw new IOException("mod déjà présent / version imposée différente : "+id);
            }
            for (Candidate c:plan) if(!Collections.disjoint(c.modIds,ids)||c.filename.equalsIgnoreCase(str(f,"filename")))
                throw new IOException("dépendances en conflit");
            plan.add(new Candidate(pid,str(v,"id"),str(f,"filename"),temp,ids));
        } finally { visiting.remove(pid); }
    }
    private void commit(List<Candidate> plan) throws IOException {
        if(readMode(config)==Mode.OFF || readMode(config)==null)throw new IOException("installation désactivée");
        scan(); List<Path> created=new ArrayList<>();
        try {
            Set<String> names=new HashSet<>();
            try(var files=Files.list(mods)) {
                files.forEach(p->names.add(p.getFileName().toString().toLowerCase(Locale.ROOT)));
            }
            for (Candidate c:plan) {
                if(c.modIds.stream().anyMatch(installed::containsKey)||!names.add(c.filename.toLowerCase(Locale.ROOT)))
                    throw new IOException("nouveau doublon détecté");
            }
            Map<String,String> prospective=new HashMap<>(versions);
            for(Candidate c:plan)prospective.putAll(metadata(c.file).versions);
            for(Candidate c:plan)for(Requirement dep:metadata(c.file).requirements) {
                if(!satisfies(prospective.get(dep.id),dep.range))
                    throw new IOException("dépendance Forge manquante ou incompatible : "+dep.owner+" → "+dep.id+" "+dep.range);
            }
            for (Candidate c:plan) {
                Path dest=mods.resolve(c.filename);
                Files.move(c.file,dest); // No REPLACE_EXISTING. Never modifies an installed JAR.
                created.add(dest);
            }
            for(Candidate c:plan) installedProjects.add(c.project);
        } catch(IOException e) {
            for(Path path:created) try { Files.deleteIfExists(path); } catch(IOException rollback) { e.addSuppressed(rollback); }
            throw e;
        }
    }
    public Result install(Consumer<String> progress) {
        List<String> lines=new ArrayList<>(); int count=0;
        try {
            Files.createDirectories(config);
            scan();
            for(Target t:TARGETS) {
                if(readMode(config)==Mode.OFF || readMode(config)==null)break;
                String line;
                if(existing(t)) line=t.name+" : déjà présent (conservé)";
                else {
                    Path stage=Files.createTempDirectory(config,"download-");
                    try {
                        List<Candidate> plan=new ArrayList<>();
                        resolve(t.slug,"",stage,plan,new HashSet<>(),0);
                        // Respect the current mode if the user disabled the manager.
                        if (readMode(config)==Mode.OFF || readMode(config)==null) throw new IOException("installation désactivée");
                        commit(plan);
                        count+=plan.size();
                        line=t.name+" : "+(plan.isEmpty()?"déjà présent": "installé ("+plan.size()+" fichier(s))");
                    } catch(Exception e) {
                        String reason=Objects.toString(e.getMessage(),e.getClass().getSimpleName()).replaceAll("[\\r\\n]"," ");
                        line=t.name+" : ignoré — "+reason.substring(0,Math.min(150,reason.length()));
                    } finally {
                        try(var paths=Files.list(stage)) { for(Path path:paths.toList()) Files.deleteIfExists(path); }
                        Files.deleteIfExists(stage);
                    }
                }
                lines.add(line); progress.accept(line);
                scan();
            }
            lines.add("AllTheLeaks : https://www.curseforge.com/minecraft/mc-mods/alltheleaks (manuel).");
            lines.add("Noisium : https://modrinth.com/mod/noisium-unofficial-forge-port (port non officiel, manuel).");
            lines.add("Acedium : expérimental, installation manuelle uniquement.");
        } catch(Exception e) {
            lines.add("Arrêt sécurisé : "+Objects.toString(e.getMessage(),"erreur"));
        }
        lines.add(count+" JAR ajouté(s). Redémarrer Minecraft pour les charger.");
        try { Files.write(config.resolve("rapport.txt"),lines,StandardCharsets.UTF_8); }
        catch(IOException ignored) { }
        return new Result(count,List.copyOf(lines));
    }
}
