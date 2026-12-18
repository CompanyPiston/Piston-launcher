package pojlib.util.json;

public class ModsJson {
    public Version[] versions;

    public static class Version {
        public String name;
        public String loader; // null = Fabric (old files)
        public ProjectInfo[] coreMods;
        public ProjectInfo[] defaultMods;
    }
}
