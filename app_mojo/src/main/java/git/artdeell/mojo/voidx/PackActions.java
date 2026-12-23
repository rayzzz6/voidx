package git.artdeell.mojo.voidx;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * VoidX: helpers behind the "Mods and packs" menu. Copies mods and resource packs into the
 * selected profile and installs a performance mod set from the official Modrinth API.
 */
public final class PackActions {
    private static final String API = "https://api.modrinth.com/v2";
    private static final String USER_AGENT = "rayzzz6/voidx (github.com/rayzzz6/voidx)";
    private static final String[][] FABRIC_PACK = {
            {"sodium", "Sodium"},
            {"lithium", "Lithium"},
            {"ferrite-core", "FerriteCore"},
            {"immediatelyfast", "ImmediatelyFast"},
            {"entityculling", "Entity Culling"}
    };

    private PackActions() {}

    /** Copies picked files with the given extension into targetDir. Returns how many were copied. */
    public static int copyFiles(Context context, List<Uri> uris, File targetDir, String extension) throws IOException {
        if (!targetDir.isDirectory() && !targetDir.mkdirs()) {
            throw new IOException("Cannot create " + targetDir);
        }
        ContentResolver resolver = context.getContentResolver();
        int copied = 0;
        for (Uri uri : uris) {
            String name = displayName(resolver, uri);
            if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(extension)) continue;
            File out = new File(targetDir, new File(name).getName());
            try (InputStream in = resolver.openInputStream(uri)) {
                if (in == null) continue;
                try (OutputStream os = new FileOutputStream(out)) {
                    byte[] buffer = new byte[64 * 1024];
                    int read;
                    while ((read = in.read(buffer)) > 0) os.write(buffer, 0, read);
                }
            }
            copied++;
        }
        return copied;
    }

    @Nullable
    private static String displayName(ContentResolver resolver, Uri uri) {
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) return cursor.getString(0);
        } catch (RuntimeException ignored) {
        }
        return uri.getLastPathSegment();
    }

    /** Returns {loader, minecraftVersion} for Fabric and Quilt profiles, or null for anything else. */
    @Nullable
    public static String[] parseLoader(@Nullable String versionId) {
        if (versionId == null) return null;
        Matcher m = Pattern.compile("^(fabric|quilt)-loader-[^-]+-(.+)$").matcher(versionId);
        if (!m.matches()) return null;
        return new String[]{m.group(1), m.group(2)};
    }

    /**
     * Installs the performance mods that have a build for this Minecraft version. Returns one
     * status line per mod. Files are checked against Modrinth's SHA-1 hashes.
     */
    public static List<String> installPerformancePack(String loader, String minecraftVersion, File modsDir) throws IOException {
        if (!modsDir.isDirectory() && !modsDir.mkdirs()) throw new IOException("Cannot create " + modsDir);
        List<String> lines = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        ArrayDeque<String[]> queue = new ArrayDeque<>();
        for (String[] mod : FABRIC_PACK) queue.add(mod);
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 40) {
            String[] item = queue.removeFirst();
            String project = item[0];
            String label = item[1];
            if (!seen.add(project)) continue;
            try {
                if (isPresent(modsDir, project)) {
                    lines.add(label + ": already installed");
                    continue;
                }
                JSONObject version = pickVersion(project, minecraftVersion, loader);
                if (version == null) {
                    lines.add(label + ": no build for " + minecraftVersion);
                    continue;
                }
                JSONObject file = primaryFile(version);
                String name = file.getString("filename");
                if (alreadyHasFile(modsDir, name)) {
                    lines.add(label + ": already installed");
                    continue;
                }
                download(file.getString("url"), new File(modsDir, new File(name).getName()),
                        file.getJSONObject("hashes").getString("sha1"));
                lines.add(label + ": installed");

                JSONArray deps = version.optJSONArray("dependencies");
                if (deps != null) {
                    for (int i = 0; i < deps.length(); i++) {
                        JSONObject dep = deps.getJSONObject(i);
                        if ("required".equals(dep.optString("dependency_type")) && !dep.isNull("project_id")) {
                            queue.addLast(new String[]{dep.getString("project_id"), label + " dependency"});
                        }
                    }
                }
            } catch (Exception e) {
                lines.add(label + ": failed (" + e.getMessage() + ")");
            }
        }
        return lines;
    }

    /** Searches Modrinth. type is "mod" or "resourcepack". Returns {projectId, title} pairs. */
    public static List<String[]> search(String query, String type, String mc, String loader) throws Exception {
        JSONArray facets = new JSONArray();
        facets.put(new JSONArray().put("project_type:" + type));
        facets.put(new JSONArray().put("versions:" + mc));
        if ("mod".equals(type)) {
            JSONArray loaders = new JSONArray().put("categories:" + loader);
            if ("quilt".equals(loader)) loaders.put("categories:fabric");
            facets.put(loaders);
        }
        String body = getText(API + "/search?limit=30&query=" + enc(query) + "&facets=" + enc(facets.toString())
                + "&index=" + (query.isEmpty() ? "downloads" : "relevance"));
        List<String[]> results = new ArrayList<>();
        if (body == null) return results;
        JSONArray hits = new JSONObject(body).getJSONArray("hits");
        for (int i = 0; i < hits.length(); i++) {
            JSONObject hit = hits.getJSONObject(i);
            results.add(new String[]{hit.getString("project_id"), hit.getString("title")});
        }
        return results;
    }

    /** Downloads one project. Mods also get their required dependencies. */
    public static String installProject(String id, String title, String type, String mc, String loader,
                                        File dir) throws Exception {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create " + dir);
        boolean isMod = "mod".equals(type);
        ArrayDeque<String[]> queue = new ArrayDeque<>();
        queue.add(new String[]{id, title});
        Set<String> seen = new HashSet<>();
        StringBuilder report = new StringBuilder();
        while (!queue.isEmpty() && seen.size() < 20) {
            String[] item = queue.removeFirst();
            if (!seen.add(item[0])) continue;
            JSONObject version = pickVersion(item[0], mc, isMod ? loader : "shader".equals(type) ? "iris" : "minecraft");
            if (version == null) {
                report.append(item[1]).append(": no build for ").append(mc).append('\n');
                continue;
            }
            JSONObject file = primaryFile(version);
            String name = new File(file.getString("filename")).getName();
            if (isMod ? alreadyHasFile(dir, name) : new File(dir, name).exists()) {
                report.append(name).append(": already installed\n");
            } else {
                download(file.getString("url"), new File(dir, name),
                        file.getJSONObject("hashes").getString("sha1"));
                report.append(name).append(": downloaded\n");
            }
            JSONArray deps = isMod ? version.optJSONArray("dependencies") : null;
            if (deps == null) continue;
            for (int i = 0; i < deps.length(); i++) {
                JSONObject dep = deps.getJSONObject(i);
                if ("required".equals(dep.optString("dependency_type")) && !dep.isNull("project_id")) {
                    queue.addLast(new String[]{dep.getString("project_id"), title + " dependency"});
                }
            }
        }
        return report.toString();
    }

    private static String normalize(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toLowerCase(Locale.ROOT).toCharArray()) {
            if (Character.isLetterOrDigit(c)) sb.append(c);
        }
        return sb.toString();
    }

    private static List<String> jarNames(File dir) {
        List<String> names = new ArrayList<>();
        File[] files = dir.listFiles();
        if (files == null) return names;
        for (File f : files) {
            if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(".jar")) names.add(f.getName());
        }
        return names;
    }

    private static boolean isPresent(File dir, String slug) {
        String key = normalize(slug);
        for (String name : jarNames(dir)) {
            if (normalize(name).contains(key)) return true;
        }
        return false;
    }

    private static String projectKey(String fileName) {
        Matcher m = Pattern.compile("^(.*?)[-_+ ]v?\\d").matcher(fileName);
        String base = m.find() ? m.group(1) : fileName.replaceAll("\\.jar$", "");
        return normalize(base);
    }

    private static boolean alreadyHasFile(File dir, String fileName) {
        if (new File(dir, fileName).exists()) return true;
        String key = projectKey(fileName);
        if (key.isEmpty()) return false;
        for (String name : jarNames(dir)) {
            if (projectKey(name).equals(key)) return true;
        }
        return false;
    }

    @Nullable
    private static JSONObject pickVersion(String project, String mc, String loader) throws Exception {
        JSONArray loaders = new JSONArray();
        loaders.put(loader);
        if ("quilt".equals(loader)) loaders.put("fabric");
        JSONArray games = new JSONArray();
        games.put(mc);
        String url = API + "/project/" + enc(project) + "/version?game_versions=" + enc(games.toString())
                + "&loaders=" + enc(loaders.toString());
        String body = getText(url);
        if (body == null) return null;
        JSONArray arr = new JSONArray(body);
        if (arr.length() == 0) return null;
        JSONObject firstBeta = null;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject v = arr.getJSONObject(i);
            String type = v.optString("version_type");
            if ("release".equals(type)) return v;
            if (firstBeta == null && "beta".equals(type)) firstBeta = v;
        }
        return firstBeta != null ? firstBeta : arr.getJSONObject(0);
    }

    private static JSONObject primaryFile(JSONObject version) throws Exception {
        JSONArray files = version.getJSONArray("files");
        for (int i = 0; i < files.length(); i++) {
            JSONObject f = files.getJSONObject(i);
            if (f.optBoolean("primary")) return f;
        }
        return files.getJSONObject(0);
    }

    private static void download(String url, File dest, String sha1) throws Exception {
        File part = new File(dest.getPath() + ".part");
        HttpURLConnection conn = open(url);
        try (InputStream in = conn.getInputStream(); OutputStream os = new FileOutputStream(part)) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) > 0) os.write(buffer, 0, read);
        } finally {
            conn.disconnect();
        }
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        try (InputStream in = new java.io.FileInputStream(part)) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) > 0) md.update(buffer, 0, read);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : md.digest()) hex.append(String.format(Locale.ROOT, "%02x", b));
        if (!hex.toString().equalsIgnoreCase(sha1)) {
            part.delete();
            throw new IOException("hash mismatch, file discarded");
        }
        if (dest.exists()) dest.delete();
        if (!part.renameTo(dest)) throw new IOException("could not save " + dest.getName());
    }

    /** Returns null for HTTP 404. */
    @Nullable
    private static String getText(String url) throws IOException {
        HttpURLConnection conn = open(url);
        try {
            if (conn.getResponseCode() == 404) return null;
            if (conn.getResponseCode() != 200) throw new IOException("Modrinth returned HTTP " + conn.getResponseCode());
            try (InputStream in = conn.getInputStream()) {
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[16 * 1024];
                int read;
                while ((read = in.read(buffer)) > 0) bos.write(buffer, 0, read);
                return bos.toString("UTF-8");
            }
        } finally {
            conn.disconnect();
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("User-Agent", USER_AGENT);
        return conn;
    }

    private static String enc(String s) throws IOException {
        return URLEncoder.encode(s, "UTF-8");
    }
}
