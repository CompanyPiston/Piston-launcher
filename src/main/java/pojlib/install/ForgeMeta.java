package pojlib.install;


import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import pojlib.APIHandler;
import pojlib.util.download.DownloadUtils;

/** Forge metadata. Uses the official promotions file: one "recommended"/"latest" build per Minecraft version. */
public class ForgeMeta {
    public static final String PROMOS = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json";
    public static final String MAVEN = "https://maven.minecraftforge.net/net/minecraftforge/forge";

    public static class Promos {
        public Map<String, String> promos;
    }

    private static Promos cache;

    private static Promos promos() {
        if (cache == null) cache = APIHandler.getFullUrl(PROMOS, Promos.class);
        return cache;
    }

    /** All Minecraft versions that have a Forge build, newest first as published. */
    public static List<String> getGameVersions() {
        Set<String> out = new LinkedHashSet<>();
        Promos p = promos();
        if (p == null || p.promos == null) return new ArrayList<>();
        for (String key : p.promos.keySet()) {
            int i = key.lastIndexOf('-');
            if (i > 0) out.add(key.substring(0, i));
        }
        return new ArrayList<>(out);
    }

    /** Recommended build if there is one, otherwise the latest. Returns null if the version has no Forge. */
    public static String getBuild(String mcVersion) {
        Promos p = promos();
        if (p == null || p.promos == null) return null;
        String v = p.promos.get(mcVersion + "-recommended");
        return v != null ? v : p.promos.get(mcVersion + "-latest");
    }

    public static String installerUrl(String mcVersion, String build) {
        String full = mcVersion + "-" + build;
        return MAVEN + "/" + full + "/forge-" + full + "-installer.jar";
    }

    /** Downloads the installer into gameDir/installers and returns it. */
    public static File downloadInstaller(String mcVersion, String build, String gameDir) throws IOException {
        File f = new File(gameDir + "/installers/forge-" + mcVersion + "-" + build + "-installer.jar");
        if (!f.exists()) DownloadUtils.downloadFile(installerUrl(mcVersion, build), f);
        return f;
    }

    /** version.json of the loader (modern installers ship it as /version.json, legacy ones inside install_profile). */
    public static VersionInfo getVersionInfo(File installer) throws IOException {
        VersionInfo modern = InstallerJar.readJson(installer, "version.json", VersionInfo.class);
        if (modern != null) return modern;
        InstallProfile.Legacy legacy = InstallerJar.readJson(installer, "install_profile.json", InstallProfile.Legacy.class);
        return legacy == null ? null : legacy.versionInfo;
    }

    public static InstallProfile getInstallProfile(File installer) throws IOException {
        return InstallerJar.readJson(installer, "install_profile.json", InstallProfile.class);
    }
}
