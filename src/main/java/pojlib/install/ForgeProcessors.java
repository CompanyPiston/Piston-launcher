package pojlib.install;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import pojlib.util.GsonUtils;
import pojlib.util.Logger;
import pojlib.util.download.DownloadUtils;

/**
 * Prepares the post-install "processors" of modern Forge/NeoForge (they produce the patched client jar).
 *
 * This class only builds the PLAN (plain java command lines, saved to gameDir/installers/<key>.plan.json) and
 * unpacks/downloads everything the processors need. Running it needs a JVM, and HotSpot can only be created
 * once per Android process (the game itself uses that one), so the plan must be executed by a separate
 * process, e.g. a Service declared with android:process=":forgeinstall" that calls VMLauncher.launchJVM
 * once per step. See README-MULTILOADER.md.
 */
public class ForgeProcessors {

    public static class Step {
        public String mainJar;          // jar containing Main-Class, absolute path
        public List<String> classpath;  // absolute paths
        public List<String> args;
    }

    public static class Plan {
        public List<Step> steps = new ArrayList<>();
    }

    /** Key of one loader build, e.g. forge-1.20.1-47.3.0 or neoforge-21.1.172 (processors are per build). */
    public static String key(String loader, String mcVersion, String build) {
        return "NeoForge".equals(loader) ? "neoforge-" + build : "forge-" + mcVersion + "-" + build;
    }

    public static File planFile(String gameDir, String key) {
        return new File(gameDir + "/installers/" + key + ".plan.json");
    }

    /** The service that runs the plan creates this marker when every step succeeded. */
    public static File doneMarker(String gameDir, String key) {
        return new File(gameDir + "/installers/" + key + ".done");
    }

    public static boolean isDone(String gameDir, String key) {
        return doneMarker(gameDir, key).exists();
    }

    public static Plan prepare(File installer, InstallProfile profile, String gameDir, String mcClientJar, String key) throws IOException {
        String libs = gameDir + "/libraries/";
        Plan plan = new Plan();
        if (profile == null) return plan;

        // 1) Artifacts bundled in the installer (maven/ folder) -> libraries/
        if (profile.libraries != null) {
            for (VersionInfo.Library lib : profile.libraries) {
                if (lib.downloads == null || lib.downloads.artifact == null) continue;
                VersionInfo.Library.Artifact a = lib.downloads.artifact;
                File out = new File(libs + a.path);
                if (out.exists()) continue;
                if (InstallerJar.extract(installer, "maven/" + a.path, out)) continue;
                if (a.url != null && !a.url.isEmpty()) DownloadUtils.downloadFile(a.url, out, a.size);
            }
        }

        // 2) data map: [maven:coords] -> path, 'literal', /path/inside/installer -> extracted file
        Map<String, InstallProfile.Sided> data = profile.data;
        if (profile.processors == null) return plan;

        for (InstallProfile.Processor p : profile.processors) {
            if (!p.runsOnClient()) continue;
            Step s = new Step();
            s.mainJar = mavenPath(libs, p.jar);
            s.classpath = new ArrayList<>();
            if (p.classpath != null) for (String c : p.classpath) s.classpath.add(mavenPath(libs, c));
            s.classpath.add(s.mainJar);
            s.args = new ArrayList<>();
            if (p.args != null) for (String arg : p.args) s.args.add(resolve(arg, data, libs, gameDir, mcClientJar, installer));
            plan.steps.add(s);
        }
        GsonUtils.objectToJsonFile(planFile(gameDir, key).getAbsolutePath(), plan);
        Logger.getInstance().appendToLog("Forge: prepared " + plan.steps.size() + " installer processors");
        return plan;
    }

    private static String resolve(String arg, Map<String, InstallProfile.Sided> data, String libs, String gameDir, String mcJar, File installer) throws IOException {
        if (arg.startsWith("{") && arg.endsWith("}")) {
            String key = arg.substring(1, arg.length() - 1);
            switch (key) {
                case "SIDE": return "client";
                case "MINECRAFT_JAR": return mcJar;
                case "ROOT": return gameDir;
                case "INSTALLER": return installer.getAbsolutePath();
                case "LIBRARY_DIR": return libs;
            }
            InstallProfile.Sided d = data == null ? null : data.get(key);
            if (d == null || d.client == null) return arg;
            return resolve(d.client, data, libs, gameDir, mcJar, installer);
        }
        if (arg.startsWith("[") && arg.endsWith("]")) return mavenPath(libs, arg.substring(1, arg.length() - 1));
        if (arg.startsWith("'") && arg.endsWith("'")) return arg.substring(1, arg.length() - 1);
        if (arg.startsWith("/")) { // file inside the installer
            File out = new File(gameDir + "/installers/data" + arg);
            if (!out.exists()) InstallerJar.extract(installer, arg.substring(1), out);
            return out.getAbsolutePath();
        }
        return arg;
    }

    /** group:artifact:version[:classifier][@ext] -> libraries path */
    public static String mavenPath(String libs, String coord) {
        String ext = "jar";
        int at = coord.indexOf('@');
        if (at >= 0) { ext = coord.substring(at + 1); coord = coord.substring(0, at); }
        String[] p = coord.split(":");
        String file = p[1] + "-" + p[2] + (p.length > 3 ? "-" + p[3] : "") + "." + ext;
        return libs + p[0].replace('.', '/') + "/" + p[1] + "/" + p[2] + "/" + file;
    }
}
