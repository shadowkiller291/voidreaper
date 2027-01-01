"""Warm Forge's local Mavenizer cache using the official repository and longer timeouts."""
import concurrent.futures, hashlib, json, os, re, subprocess, zipfile
from pathlib import Path

cache = Path(os.environ.get("GRADLE_USER_HOME", Path.home()/".gradle"))/"caches/minecraftforge/forgegradle/mavenizer/caches/maven/forge"
props = dict(line.split("=", 1) for line in Path("gradle.properties").read_text().splitlines() if "=" in line and not line.startswith("#"))

def fetch(coord):
    if not re.fullmatch(r"[a-zA-Z0-9._:+@-]+", coord) or ".." in coord:
        return
    base, _, ext = coord.partition("@")
    group, name, ver, *classifier = base.split(":")
    rel = f"{group.replace('.', '/')}/{name}/{ver}/{'-'.join([name, ver, *classifier])}.{ext or 'jar'}"
    target = cache/rel
    if target.is_file():
        return target
    url = "https://maven.minecraftforge.net/" + rel
    def read(suffix):
        return subprocess.check_output(["curl","-fsSL","--retry","2","--max-time","60","--proto","=https",url+suffix])
    try:
        expected = read(".sha1").decode().split()[0].lower()
        body = read("")
        if hashlib.sha1(body).hexdigest() != expected:
            raise ValueError(f"Bad checksum for {coord}")
        target.parent.mkdir(parents=True,exist_ok=True)
        target.write_bytes(body)
        print("Cached", coord, flush=True)
        return target
    except subprocess.CalledProcessError:
        print("Leave to Gradle:", coord, flush=True)

def config(coord):
    path = fetch(coord)
    if not path:
        return {}
    with zipfile.ZipFile(path) as jar:
        return json.loads(jar.read("config.json"))

forge = f"net.minecraftforge:forge:{props['minecraft_version']}-{props['forge_version']}"
userdev = config(forge+":userdev")
mcp = config(userdev["mcp"]) if "mcp" in userdev else {}
coords = {forge+":universal", forge+":sources"}
coords.update(f["version"] for f in mcp.get("functions",{}).values() if "version" in f)
coords.update({"net.minecraftforge:mergetool:1.2.5:fatjar", "net.minecraftforge:accesstransformers:8.2.17:fatjar", "net.minecraftforge:renamer:2.0.4:all", "net.minecraftforge:installertools:1.4.5:fatjar", "net.minecraftforge:jar-stubify:1.0.0", "net.minecraftforge:facade:1.0.2", "net.minecraftforge:mcpcleanup:2.4.5:fatjar"})
coords.update(userdev.get("libraries", []))
coords.update(mcp.get("libraries", {}).get("joined", []))
coords.update(userdev.get("modules", []))
with concurrent.futures.ThreadPoolExecutor(8) as pool:
    list(pool.map(fetch, sorted(coords)))

# MCPTaskFactory keeps a separate repository for its tool classpath.
for entry in mcp.get("functions", {}).values():
    source = fetch(entry["version"])
    if source:
        target = cache.parent/"mcp-tools"/source.relative_to(cache)
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(source.read_bytes())

# Gradle needs module metadata even for classifier-only dependencies.
metadata = {":".join(c.split("@")[0].split(":")[:3])+"@pom" for c in coords
            if c.startswith(("net.minecraftforge:", "cpw.mods:", "org.spongepowered:"))}
with concurrent.futures.ThreadPoolExecutor(8) as pool:
    list(pool.map(fetch, sorted(metadata)))
