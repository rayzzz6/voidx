package git.artdeell.mojo.voidx;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.net.*;
import java.util.*;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.Tools;

/** VoidX: full screen Modrinth browser. */
public final class ContentBrowser {
    private static final String[][] TABS = {
            {"mod", "Mods", "mods"},
            {"resourcepack", "Resource packs", "resourcepacks"},
            {"shader", "Shaders", "shaderpacks"}};
    private static final String[] SORTS = {"relevance", "downloads", "updated", "newest"};
    private final Map<String, Bitmap> icons = new HashMap<>();
    private final Activity activity;
    private final String mc, loader;
    private final File gameDir;
    private final Button[] tabButtons = new Button[TABS.length];
    private LinearLayout list;
    private EditText search;
    private Spinner sort;
    private int tab, offset, generation;

    private ContentBrowser(Activity a, String mc, String loader, File gameDir) {
        this.activity = a;
        this.mc = mc;
        this.loader = loader;
        this.gameDir = gameDir;
    }

    public static void show(Activity a, String mc, String loader, File gameDir, Runnable more) {
        new ContentBrowser(a, mc, loader, gameDir).open(more);
    }

    private int dp(int v) {
        return Math.round(v * activity.getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, int size, int color) {
        TextView t = new TextView(activity);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private Button button(String label, View.OnClickListener l) {
        Button b = new Button(activity);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private void open(Runnable more) {
        boolean wide = activity.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        Dialog dialog = new Dialog(activity, android.R.style.Theme_DeviceDefault_NoActionBar);
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(14, 8, 26));
        root.setFitsSystemWindows(true);

        LinearLayout tabs = new LinearLayout(activity);
        tabs.setOrientation(wide ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            tabButtons[i] = button(TABS[i][1], v -> select(index));
            tabs.addView(tabButtons[i]);
        }
        tabs.addView(button("From file / more", v -> more.run()));
        tabs.addView(button("Close", v -> dialog.dismiss()));
        if (wide) {
            root.addView(tabs, new LinearLayout.LayoutParams(dp(150), -1));
        } else {
            HorizontalScrollView scroller = new HorizontalScrollView(activity);
            scroller.addView(tabs);
            root.addView(scroller, new LinearLayout.LayoutParams(-1, -2));
        }

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(activity);
        search = new EditText(activity);
        search.setHint("Search name");
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(Color.GRAY);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, action, event) -> {
            reload();
            return true;
        });
        bar.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        sort = new Spinner(activity);
        sort.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Relevance", "Downloads", "Updated", "Newest"}));
        bar.addView(sort);
        bar.addView(button("Search", v -> reload()));
        content.addView(bar);
        content.addView(text("  Minecraft " + mc + "  •  Modrinth", 12, Color.LTGRAY));

        ScrollView scroll = new ScrollView(activity);
        list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(content, wide ? new LinearLayout.LayoutParams(0, -1, 1)
                : new LinearLayout.LayoutParams(-1, 0, 1));

        dialog.setContentView(root);
        dialog.show();
        select(0);
    }

    private void select(int index) {
        tab = index;
        for (int i = 0; i < tabButtons.length; i++) tabButtons[i].setAlpha(i == index ? 1f : 0.5f);
        reload();
    }

    private void reload() {
        offset = 0;
        generation++;
        list.removeAllViews();
        if (tab == 0 && loader.isEmpty()) {
            list.addView(text("Mods need a Fabric or Quilt profile.", 16, Color.WHITE));
            return;
        }
        load();
    }

    private void load() {
        final int current = generation;
        final String type = TABS[tab][0];
        final String query = search.getText().toString().trim();
        final String index = SORTS[sort.getSelectedItemPosition()];
        final int from = offset;
        TextView status = text("Loading…", 14, Color.LTGRAY);
        list.addView(status);
        MojoApplication.sExecutorService.submit(() -> {
            try {
                JSONArray facets = new JSONArray();
                facets.put(new JSONArray().put("project_type:" + type));
                facets.put(new JSONArray().put("versions:" + mc));
                if ("mod".equals(type)) {
                    JSONArray any = new JSONArray().put("categories:" + loader);
                    if ("quilt".equals(loader)) any.put("categories:fabric");
                    facets.put(any);
                }
                if ("shader".equals(type)) facets.put(new JSONArray().put("categories:iris"));
                String url = "https://api.modrinth.com/v2/search?limit=20&offset=" + from
                        + "&index=" + index + "&query=" + URLEncoder.encode(query, "UTF-8")
                        + "&facets=" + URLEncoder.encode(facets.toString(), "UTF-8");
                JSONArray hits = new JSONObject(new String(fetch(url), "UTF-8")).getJSONArray("hits");
                Tools.MAIN_HANDLER.post(() -> {
                    if (current != generation) return;
                    list.removeView(status);
                    for (int i = 0; i < hits.length(); i++) addCard(hits.optJSONObject(i), type);
                    offset = from + hits.length();
                    if (offset == 0) list.addView(text("Nothing found.", 16, Color.WHITE));
                    if (hits.length() == 20) {
                        Button next = button("Load more", null);
                        next.setOnClickListener(v -> {
                            list.removeView(next);
                            load();
                        });
                        list.addView(next);
                    }
                });
            } catch (Exception e) {
                Tools.MAIN_HANDLER.post(() -> {
                    if (current == generation) status.setText("Failed: " + e.getMessage());
                });
            }
        });
    }

    private void addCard(JSONObject hit, String type) {
        if (hit == null) return;
        String id = hit.optString("project_id");
        String title = hit.optString("title");
        File dir = new File(gameDir, TABS[tab][2]);

        LinearLayout card = new LinearLayout(activity);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(38, 24, 62));
        background.setCornerRadius(dp(10));
        card.setBackground(background);

        ImageView icon = new ImageView(activity);
        card.addView(icon, new LinearLayout.LayoutParams(dp(64), dp(64)));
        loadIcon(icon, hit.optString("icon_url"));

        LinearLayout info = new LinearLayout(activity);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(10), 0, 0, 0);
        info.addView(text(title, 16, Color.WHITE));
        TextView summary = text(hit.optString("description"), 12, Color.LTGRAY);
        summary.setMaxLines(2);
        info.addView(summary);
        info.addView(text(String.format(Locale.US, "%,d downloads  •  %s",
                hit.optLong("downloads"), hit.optString("author")), 11, Color.rgb(190, 160, 255)));
        card.addView(info, new LinearLayout.LayoutParams(0, -2, 1));

        card.setOnClickListener(v -> new android.app.AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(hit.optString("description"))
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Download", (d, w) -> install(id, title, type, dir))
                .show());

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(dp(8), dp(4), dp(8), dp(4));
        list.addView(card, params);
    }

    private void install(String id, String title, String type, File dir) {
        Toast.makeText(activity, "Downloading " + title + "…", Toast.LENGTH_SHORT).show();
        MojoApplication.sExecutorService.submit(() -> {
            String report;
            try {
                report = PackActions.installProject(id, title, type, mc, loader, dir);
            } catch (Exception e) {
                report = "Download failed: " + e.getMessage();
            }
            String message = report;
            Tools.MAIN_HANDLER.post(() ->
                    Toast.makeText(activity, message, Toast.LENGTH_LONG).show());
        });
    }

    private void loadIcon(ImageView view, String url) {
        if (url.isEmpty() || "null".equals(url)) return;
        Bitmap cached = icons.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        MojoApplication.sExecutorService.submit(() -> {
            try {
                byte[] data = fetch(url);
                Bitmap bitmap = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (bitmap == null) return;
                Bitmap small = Bitmap.createScaledBitmap(bitmap, dp(64), dp(64), true);
                Tools.MAIN_HANDLER.post(() -> {
                    icons.put(url, small);
                    view.setImageBitmap(small);
                });
            } catch (Exception ignored) {
            }
        });
    }

    private static byte[] fetch(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "rayzzz6/voidx (github.com/rayzzz6/voidx)");
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }
}
