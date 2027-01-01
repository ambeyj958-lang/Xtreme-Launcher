package net.kdt.pojavlaunch.fragments;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

public class StoreFragment extends Fragment {
    public static final String TAG = "StoreFragment";
    private String currentType = "mod";
    private final List<String> itemTitles = new ArrayList<>();
    private final List<String> projectIds = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private TextView statusText;

    public StoreFragment() {
        super(R.layout.fragment_store);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        EditText searchInput = view.findViewById(R.id.store_search_input);
        Button searchBtn = view.findViewById(R.id.store_search_btn);
        Button tabMods = view.findViewById(R.id.tab_mods);
        Button tabShaders = view.findViewById(R.id.tab_shaders);
        Button tabResourcePacks = view.findViewById(R.id.tab_resourcepacks);
        statusText = view.findViewById(R.id.store_status_text);
        ListView listView = view.findViewById(R.id.store_list_view);

        adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, itemTitles);
        listView.setAdapter(adapter);

        tabMods.setOnClickListener(v -> {
            currentType = "mod";
            tabMods.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF1F6FEB));
            tabShaders.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF30363D));
            tabResourcePacks.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF30363D));
            fetchItems(searchInput.getText().toString().trim());
        });

        tabShaders.setOnClickListener(v -> {
            currentType = "shader";
            tabMods.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF30363D));
            tabShaders.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF1F6FEB));
            tabResourcePacks.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF30363D));
            fetchItems(searchInput.getText().toString().trim());
        });

        tabResourcePacks.setOnClickListener(v -> {
            currentType = "resourcepack";
            tabMods.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF30363D));
            tabShaders.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF30363D));
            tabResourcePacks.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF1F6FEB));
            fetchItems(searchInput.getText().toString().trim());
        });

        searchBtn.setOnClickListener(v -> fetchItems(searchInput.getText().toString().trim()));

        listView.setOnItemClickListener((parent, itemView, position, id) -> {
            if (position < projectIds.size()) {
                downloadLatestFile(projectIds.get(position), itemTitles.get(position));
            }
        });

        fetchItems("");
    }

    private File getGameDir() {
        String currentProfile = LauncherPreferences.DEFAULT_PREF.getString("currentProfile", "");
        LauncherProfiles.load();
        MinecraftProfile profileObj = LauncherProfiles.mainProfileJson.profiles.get(currentProfile);
        if (profileObj == null) return new File(Tools.DIR_GAME_NEW);
        return Tools.getGameDirPath(profileObj);
    }

    private void fetchItems(String query) {
        statusText.setText("Searching Modrinth (" + currentType + ")...");
        new Thread(() -> {
            try {
                String encodedQuery = URLEncoder.encode(query, "UTF-8");
                String facets = URLEncoder.encode("[[\"project_type:" + currentType + "\"]]", "UTF-8");
              String apiUrl = "https://" + "api.modrinth" + ".com/v2/search?query=" + encodedQuery + "&facets=" + facets + "&limit=25";
                
                

                HttpURLConnection conn = (HttpURLConnection) new URL(apiUrl).openConnection();
                conn.setRequestProperty("User-Agent", "XtremeLauncher/1.0");
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONObject json = new JSONObject(sb.toString());
                JSONArray hits = json.getJSONArray("hits");

                List<String> newTitles = new ArrayList<>();
                List<String> newIds = new ArrayList<>();
                for (int i = 0; i < hits.length(); i++) {
                    JSONObject item = hits.getJSONObject(i);
                    newTitles.add(item.getString("title") + "\n" + item.optString("description", ""));
                    newIds.add(item.getString("project_id"));
                }

                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> {
                        itemTitles.clear();
                        projectIds.clear();
                        itemTitles.addAll(newTitles);
                        projectIds.addAll(newIds);
                        adapter.notifyDataSetChanged();
                        statusText.setText("Tap any item to install (" + itemTitles.size() + " found)");
                    });
                }
            } catch (Exception e) {
                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> statusText.setText("Error loading items. Check internet."));
                }
            }
        }).start();
    }

    private void downloadLatestFile(String projectId, String title) {
        String cleanTitle = title.split("\n")[0];
        statusText.setText("Downloading: " + cleanTitle + "...");
        Toast.makeText(requireContext(), "Downloading " + cleanTitle, Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            try {
               String verUrl = "https://" + "api.modrinth" + ".com/v2/project/" + projectId + "/version";
                
                HttpURLConnection conn = (HttpURLConnection) new URL(verUrl).openConnection();
                conn.setRequestProperty("User-Agent", "XtremeLauncher/1.0");
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                JSONArray versions = new JSONArray(sb.toString());
                if (versions.length() == 0) throw new Exception("No files");
                JSONObject firstFile = versions.getJSONObject(0).getJSONArray("files").getJSONObject(0);
                String downloadUrl = firstFile.getString("url");
                String fileName = firstFile.getString("filename");

                String subFolder = "mods";
                if (currentType.equals("shader")) subFolder = "shaderpacks";
                else if (currentType.equals("resourcepack")) subFolder = "resourcepacks";

                File targetDir = new File(getGameDir(), subFolder);
                if (!targetDir.exists()) targetDir.mkdirs();
                File outFile = new File(targetDir, fileName);

                HttpURLConnection fileConn = (HttpURLConnection) new URL(downloadUrl).openConnection();
                try (InputStream in = fileConn.getInputStream();
                     FileOutputStream out = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
                }
                final String finalFolder = subFolder;
                
                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> {
         statusText.setText("Installed: " + fileName + " in /" + finalFolder);
                        
                        Toast.makeText(requireContext(), "Installed: " + fileName, Toast.LENGTH_LONG).show();
                    });
                }
            } catch (Exception e) {
                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> {
                        statusText.setText("Download failed for " + cleanTitle);
                        Toast.makeText(requireContext(), "Download failed!", Toast.LENGTH_SHORT).show();
                    });
                }
            }
        }).start();
    }
}
