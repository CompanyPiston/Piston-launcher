package pojlib.install;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import pojlib.APIHandler;
import pojlib.util.download.DownloadUtils;

/**
 * NeoForge metadata. NeoForge versions are numbered after Minecraft:
 * 21.1.172 -> 1.21.1, 21.0.x -> 1.21, 20.4.x -> 1.20.4. (1.20.1 used the old "forge" artifact and is not covered here.)
 */
public class NeoForgeMeta {
    public static final String VERSIONS = "https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge";
    public static final String MAVEN = "https://maven.neoforged.net/releases/net/neoforged/neoforge";

    public static class Versions {
        public String[] versions;
    }

    private static List<String> cache;

    private static List<String> stableVersions() {
        if (cache != null) return cache;
        cache = new ArrayList<>();
        Versions v = APIHandler.getFullUrl(VERSIONS, Versions.class);
        if (v == null || v.versions == null) return cache;
        for (String s : v.versions) {
            if (s.contains("-")) continue; // -beta, -alpha...
            cache.add(s);
        }
        return cache;
    }

    public static String toMinecraftVersion(String neoVersion) {
        String[] p = neoVersion.split("\\.");
        if (p.length < 2) return null;
        return "0".equals(p[1]) ? "1." + p[0] : "1." + p[0] + "." + p[1];
    }

    public static List<String> getGameVersions() {
        Set<String> out = new LinkedHashSet<>();
        List<String> all = stableVersions();
        for (int i = all.size() - 1; i >= 0; i--) {
            String mc = toMinecraftVersion(all.get(i));
            if (mc != null) out.add(mc);
        }
        return new ArrayList<>(out);
    }

    /** Newest stable build for the given Minecraft version. */
    public static String getBuild(String mcVersion) {
        String best = null;
        for (String v : stableVersions()) {
            if (mcVersion.equals(toMinecraftVersion(v))) best = v; // list is ascending
        }
        return best;
    }

    public static File downloadInstaller(String build, String gameDir) throws IOException {
        File f = new File(gameDir + "/installers/neoforge-" + build + "-installer.jar");
        if (!f.exists()) DownloadUtils.downloadFile(MAVEN + "/" + build + "/neoforge-" + build + "-installer.jar", f);
        return f;
    }

    public static VersionInfo getVersionInfo(File installer) throws IOException {
        return InstallerJar.readJson(installer, "version.json", VersionInfo.class);
    }

    public static InstallProfile getInstallProfile(File installer) throws IOException {
        return InstallerJar.readJson(installer, "install_profile.json", InstallProfile.class);
    }
}
