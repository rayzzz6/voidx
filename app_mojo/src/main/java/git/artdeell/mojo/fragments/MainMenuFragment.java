package git.artdeell.mojo.fragments;

import git.artdeell.mojo.MojoApplication;
import java.util.ArrayList;
import java.util.List;
import git.artdeell.mojo.voidx.PackActions;
import androidx.appcompat.app.AlertDialog;
import androidx.activity.result.contract.ActivityResultContracts;
import android.net.Uri;
import static git.artdeell.mojo.Tools.openPath;
import static git.artdeell.mojo.Tools.shareLog;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.ProgressLayout;
import com.kdt.mcgui.mcVersionSpinner;

import git.artdeell.mojo.CustomControlsActivity;
import git.artdeell.mojo.R;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.contracts.OpenDocumentWithExtension;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.utils.FileUtils;

import java.io.File;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;

    private final ActivityResultLauncher<Object> mModInstallerLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), (data)->{
                if(data != null) Tools.launchModInstaller(requireContext(), data);
            });

    private final ActivityResultLauncher<String[]> mModFilesLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(),
                    (uris) -> importFiles(uris, "mods", ".jar"));
    private final ActivityResultLauncher<String[]> mPackFilesLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(),
                    (uris) -> importFiles(uris, "resourcepacks", ".zip"));

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Button mNewsButton = view.findViewById(R.id.news_button);
        Button mDiscordButton = view.findViewById(R.id.social_media_button);
        Button mCustomControlButton = view.findViewById(R.id.custom_control_button);
        Button mInstallJarButton = view.findViewById(R.id.install_jar_button);
        Button mShareLogsButton = view.findViewById(R.id.share_logs_button);
        Button mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        mPlayButton.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) voidxAddServer();
            return false;
        });
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);

        mNewsButton.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation());
        view.findViewById(R.id.mods_packs_button).setOnClickListener(v -> openContentBrowser());
        // VoidX: alternate surface can turn the Vulkan picture sideways. Switch it off once.
        android.content.SharedPreferences voidxPrefs =
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(requireContext());
        if (!voidxPrefs.getBoolean("voidx_rotation_fix", false)) {
            voidxPrefs.edit().putBoolean("alternate_surface", false)
                    .putBoolean("voidx_rotation_fix", true).apply();
        }
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true));

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> openGameDirectory(v.getContext()));


        mNewsButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });
    }

    private void voidxAddServer() {
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null) return;
        File dir = new File(instance.getGameDirectory(), "mods").getParentFile();
        File list = new File(dir, "servers.dat");
        if (list.exists() || (!dir.isDirectory() && !dir.mkdirs())) return; // keep the player's own list
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(new java.io.FileOutputStream(list))) {
            out.writeByte(10); out.writeUTF("");
            out.writeByte(9); out.writeUTF("servers"); out.writeByte(10); out.writeInt(1);
            out.writeByte(8); out.writeUTF("name"); out.writeUTF("CentricXMC");
            out.writeByte(8); out.writeUTF("ip"); out.writeUTF("centricxmc.gta.how");
            out.writeByte(0);
            out.writeByte(0);
        } catch (java.io.IOException e) {
            android.util.Log.w("VoidX", "Could not add server", e);
        }
    }

    private void openContentBrowser() {
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null || instance.versionId == null) {
            Toast.makeText(requireContext(), R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        String[] parsed = PackActions.parseLoader(instance.versionId);
        File gameDir = new File(instance.getGameDirectory(), "mods").getParentFile();
        git.artdeell.mojo.voidx.ContentBrowser.show(requireActivity(),
                parsed == null ? instance.versionId : parsed[1],
                parsed == null ? "" : parsed[0], gameDir, this::showModsAndPacksMenu);
    }

    private void showModsAndPacksMenu() {
        String[] items = {
                getString(R.string.voidx_add_mods),
                getString(R.string.voidx_add_resource_packs),
                getString(R.string.voidx_install_perf_pack),
                "Download mods (Modrinth)",
                "Download resource packs (Modrinth)"
        };
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.voidx_mods_packs_title)
                .setItems(items, (dialog, which) -> {
                    if (which == 0) mModFilesLauncher.launch(new String[]{"*/*"});
                    else if (which == 1) mPackFilesLauncher.launch(new String[]{"*/*"});
                    else if (which == 2) installPerformancePack();
                    else showSearch(which == 3 ? "mod" : "resourcepack");
                })
                .show();
    }

    private void showSearch(String type) {
        Context context = requireContext();
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null || instance.versionId == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        boolean isMod = "mod".equals(type);
        String[] parsed = PackActions.parseLoader(instance.versionId);
        if (isMod && parsed == null) {
            Toast.makeText(context, "Mod downloads need a Fabric or Quilt profile.", Toast.LENGTH_LONG).show();
            return;
        }
        String loader = parsed == null ? "" : parsed[0];
        String mc = parsed == null ? instance.versionId : parsed[1];
        File dir = new File(instance.getGameDirectory(), isMod ? "mods" : "resourcepacks");
        android.widget.EditText input = new android.widget.EditText(context);
        input.setSingleLine(true);
        input.setHint("Name (leave empty for popular)");
        new AlertDialog.Builder(context)
                .setTitle((isMod ? "Search mods for " : "Search resource packs for ") + mc)
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Search", (d, w) ->
                        runSearch(input.getText().toString().trim(), type, mc, loader, dir))
                .show();
    }

    private void runSearch(String query, String type, String mc, String loader, File dir) {
        Context app = requireContext().getApplicationContext();
        Toast.makeText(app, "Searching Modrinth…", Toast.LENGTH_SHORT).show();
        MojoApplication.sExecutorService.submit(() -> {
            try {
                List<String[]> results = PackActions.search(query, type, mc, loader);
                Tools.MAIN_HANDLER.post(() -> showResults(results, type, mc, loader, dir));
            } catch (Exception e) {
                Tools.MAIN_HANDLER.post(() ->
                        Toast.makeText(app, "Search failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void showResults(List<String[]> results, String type, String mc, String loader, File dir) {
        if (!isAdded()) return;
        Context app = requireContext().getApplicationContext();
        if (results.isEmpty()) {
            Toast.makeText(app, "Nothing found for " + mc, Toast.LENGTH_LONG).show();
            return;
        }
        String[] titles = new String[results.size()];
        for (int i = 0; i < titles.length; i++) titles[i] = results.get(i)[1];
        new AlertDialog.Builder(requireContext())
                .setTitle("Tap to download")
                .setItems(titles, (d, which) -> {
                    String[] picked = results.get(which);
                    Toast.makeText(app, "Downloading " + picked[1] + "…", Toast.LENGTH_SHORT).show();
                    MojoApplication.sExecutorService.submit(() -> {
                        String report;
                        try {
                            report = PackActions.installProject(picked[0], picked[1], type, mc, loader, dir);
                        } catch (Exception e) {
                            report = "Download failed: " + e.getMessage();
                        }
                        String text = report;
                        Tools.MAIN_HANDLER.post(() -> Toast.makeText(app, text, Toast.LENGTH_LONG).show());
                    });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void importFiles(List<Uri> uris, String folder, String extension) {
        if (uris == null || uris.isEmpty()) return;
        Context context = requireContext().getApplicationContext();
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        File target = new File(instance.getGameDirectory(), folder);
        MojoApplication.sExecutorService.submit(() -> {
            int copied = 0;
            try {
                copied = PackActions.copyFiles(context, new ArrayList<>(uris), target, extension);
            } catch (Exception e) {
                final String message = e.getMessage();
                Tools.MAIN_HANDLER.post(() -> Toast.makeText(context, message, Toast.LENGTH_LONG).show());
                return;
            }
            final int count = copied;
            Tools.MAIN_HANDLER.post(() -> Toast.makeText(context,
                    count > 0 ? context.getString(R.string.voidx_files_added, count) : context.getString(R.string.voidx_files_none),
                    Toast.LENGTH_LONG).show());
        });
    }

    private void installPerformancePack() {
        Context context = requireContext();
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        String[] parsed = PackActions.parseLoader(instance.versionId);
        if (parsed == null) {
            Toast.makeText(context, R.string.voidx_pack_needs_loader, Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(context, R.string.voidx_pack_running, Toast.LENGTH_SHORT).show();
        File modsDir = new File(instance.getGameDirectory(), "mods");
        MojoApplication.sExecutorService.submit(() -> {
            String report;
            try {
                report = android.text.TextUtils.join("\n", PackActions.installPerformancePack(parsed[0], parsed[1], modsDir));
            } catch (Exception e) {
                report = String.valueOf(e.getMessage());
            }
            final String text = report;
            Tools.MAIN_HANDLER.post(() -> {
                if (!isAdded()) return;
                new AlertDialog.Builder(requireContext())
                        .setTitle(R.string.voidx_pack_done)
                        .setMessage(text)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
            });
        });
    }

    private void openGameDirectory(Context context) {
        Instance instance = Instances.loadSelectedInstance();
        if(instance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        File gameDirectory = instance.getGameDirectory();
        if(FileUtils.ensureDirectorySilently(gameDirectory)) {
            openPath(context, gameDirectory, false);
        }else {
            Toast.makeText(context, R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        ExtraCore.setValue(ExtraConstants.REFRESH_ACCOUNT_SPINNER, true);
    }

    private void runInstallerWithConfirmation() {
        if(!ProgressLayout.ensureNoOngoingTasks(requireContext())) return;
        mModInstallerLauncher.launch(null);
    }
}
