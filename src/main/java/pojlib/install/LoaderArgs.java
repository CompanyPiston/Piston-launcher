package pojlib.install;

import com.google.gson.internal.LinkedTreeMap;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns the "arguments" block of a Forge/NeoForge version.json into plain strings that
 * Instance.generateLaunchArgs can use. Fabric/Quilt do not need this: they only need -cp + mainClass.
 */
public class LoaderArgs {
    public final List<String> jvm = new ArrayList<>();
    public final List<String> game = new ArrayList<>();
    /** Jars that the loader wants on the module path. They must NOT also be on -cp. */
    public final List<String> modulePath = new ArrayList<>();

    public static LoaderArgs parse(VersionInfo loader, String gameDir, String mcVersion) {
        LoaderArgs out = new LoaderArgs();
        if (loader == null || loader.arguments == null) return out;
        String libDir = gameDir + "/libraries";
        collect(loader.arguments.jvm, out.jvm, libDir, loader, mcVersion);
        collect(loader.arguments.game, out.game, libDir, loader, mcVersion);

        // Pull the module path out of "-p <path>" and drop launcher-owned flags
        List<String> cleaned = new ArrayList<>();
        for (int i = 0; i < out.jvm.size(); i++) {
            String a = out.jvm.get(i);
            if (a.equals("-p") || a.equals("--module-path")) {
                if (i + 1 < out.jvm.size()) {
                    for (String p : out.jvm.get(i + 1).split(File.pathSeparator)) if (!p.isEmpty()) out.modulePath.add(p);
                    cleaned.add(a);
                    cleaned.add(out.jvm.get(i + 1));
                    i++;
                }
            } else if (a.equals("-cp") || a.equals("-classpath")) {
                i++; // Pojlib passes its own classpath
            } else if (!a.contains("${classpath}")) {
                cleaned.add(a);
            }
        }
        out.jvm.clear();
        out.jvm.addAll(cleaned);
        return out;
    }

    private static void collect(Object[] src, List<String> dst, String libDir, VersionInfo v, String mcVersion) {
        if (src == null) return;
        for (Object o : src) {
            if (o instanceof String) {
                dst.add(fill((String) o, libDir, v, mcVersion));
            } else if (o instanceof LinkedTreeMap) {
                LinkedTreeMap<?, ?> m = (LinkedTreeMap<?, ?>) o;
                if (!rulesAllow(m.get("rules"))) continue;
                Object val = m.get("value");
                if (val instanceof String) dst.add(fill((String) val, libDir, v, mcVersion));
                else if (val instanceof List) for (Object s : (List<?>) val) dst.add(fill(String.valueOf(s), libDir, v, mcVersion));
            }
        }
    }

    // Android reports as linux; features (demo, custom resolution...) are never enabled
    private static boolean rulesAllow(Object rules) {
        if (!(rules instanceof List)) return true;
        boolean allowed = false;
        for (Object r : (List<?>) rules) {
            if (!(r instanceof LinkedTreeMap)) continue;
            LinkedTreeMap<?, ?> rule = (LinkedTreeMap<?, ?>) r;
            if (rule.get("features") != null) continue;
            boolean match = true;
            Object os = rule.get("os");
            if (os instanceof LinkedTreeMap) {
                Object name = ((LinkedTreeMap<?, ?>) os).get("name");
                if (name != null && !"linux".equals(name)) match = false;
                if (((LinkedTreeMap<?, ?>) os).get("arch") != null) match = false;
            }
            if (match) allowed = "allow".equals(rule.get("action"));
        }
        return allowed;
    }

    private static String fill(String s, String libDir, VersionInfo v, String mcVersion) {
        return s.replace("${library_directory}", libDir)
                .replace("${classpath_separator}", File.pathSeparator)
                .replace("${version_name}", v.id == null ? mcVersion : v.id);
    }
}
