package pojlib.install;

import com.google.gson.Gson;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Helpers for reading the json files shipped inside Forge / NeoForge installer jars. */
public class InstallerJar {

    /** Reads a json entry from the installer and maps it to a class, or returns null if it does not exist. */
    public static <T> T readJson(File installer, String entry, Class<T> type) throws IOException {
        try (ZipFile zip = new ZipFile(installer)) {
            ZipEntry e = zip.getEntry(entry);
            if (e == null) return null;
            try (InputStreamReader r = new InputStreamReader(zip.getInputStream(e), StandardCharsets.UTF_8)) {
                return new Gson().fromJson(r, type);
            }
        }
    }

    /** Extracts a single entry (for example maven/ artifacts bundled in the installer) to a file. */
    public static boolean extract(File installer, String entry, File out) throws IOException {
        try (ZipFile zip = new ZipFile(installer)) {
            ZipEntry e = zip.getEntry(entry);
            if (e == null) return false;
            out.getParentFile().mkdirs();
            try (java.io.InputStream in = zip.getInputStream(e)) {
                java.nio.file.Files.copy(in, out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        }
    }
}
