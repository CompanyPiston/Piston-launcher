package pojlib.install;

import com.google.gson.annotations.SerializedName;

import java.util.Map;

/** install_profile.json of a modern (1.13+) Forge / NeoForge installer. */
public class InstallProfile {
    @SerializedName("spec") public int spec;
    @SerializedName("version") public String version;
    @SerializedName("json") public String json;          // e.g. "/version.json"
    @SerializedName("minecraft") public String minecraft;
    @SerializedName("data") public Map<String, Sided> data;
    @SerializedName("processors") public Processor[] processors;
    @SerializedName("libraries") public VersionInfo.Library[] libraries;

    public static class Sided {
        @SerializedName("client") public String client;
        @SerializedName("server") public String server;
    }

    public static class Processor {
        @SerializedName("sides") public String[] sides;   // null = both
        @SerializedName("jar") public String jar;         // maven coordinate
        @SerializedName("classpath") public String[] classpath;
        @SerializedName("args") public String[] args;
        @SerializedName("outputs") public Map<String, String> outputs;

        public boolean runsOnClient() {
            if (sides == null) return true;
            for (String s : sides) if ("client".equals(s)) return true;
            return false;
        }
    }

    /** Legacy (1.12.2 and older) installer profile. */
    public static class Legacy {
        @SerializedName("install") public LegacyInstall install;
        @SerializedName("versionInfo") public VersionInfo versionInfo;
    }

    public static class LegacyInstall {
        @SerializedName("path") public String path;
        @SerializedName("filePath") public String filePath;   // universal jar inside the installer
        @SerializedName("minecraft") public String minecraft;
    }
}
