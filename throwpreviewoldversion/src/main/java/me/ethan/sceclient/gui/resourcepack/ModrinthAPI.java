package me.ethan.sceclient.gui.resourcepack;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreenResourcePacks;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ModrinthAPI {
    private static final String SEARCH_URL = "https://api.modrinth.com/v2/search?facets=%5B%5B%22project_type%3Aresourcepack%22%5D%2C%5B%22versions%3A1.8.9%22%5D%5D";
    private static final Gson GSON = new Gson();
    private static final ExecutorService THREAD_POOL = Executors.newCachedThreadPool();

    public interface SearchCallback {
        void onResult(List<ModrinthPack> packs);
        void onError(Exception e);
    }

    public interface DownloadCallback {
        void onProgress(float progress);
        void onComplete();
        void onError(Exception e);
    }

    public static void searchPacks(String query, int offset, SearchCallback callback) {
        THREAD_POOL.execute(() -> {
            try {
                String searchUri = SEARCH_URL;
                if (query != null && !query.isEmpty()) {
                    searchUri += "&query=" + URLEncoder.encode(query, "UTF-8");
                }
                searchUri += "&offset=" + offset + "&limit=10";
                HttpURLConnection conn = (HttpURLConnection) new URL(searchUri).openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "CustomPvPClient/1.0");

                if (conn.getResponseCode() == 200) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    JsonObject response = new JsonParser().parse(reader).getAsJsonObject();
                    JsonArray hits = response.getAsJsonArray("hits");
                    List<ModrinthPack> packs = GSON.fromJson(hits, new TypeToken<List<ModrinthPack>>(){}.getType());
                    callback.onResult(packs);
                } else {
                    callback.onError(new Exception("HTTP Error " + conn.getResponseCode()));
                }
            } catch (Exception e) {
                callback.onError(e);
            }
        });
    }

    public static void downloadPack(ModrinthPack pack, DownloadCallback callback) {
        THREAD_POOL.execute(() -> {
            try {
                // 1. Get filtered versions (1.8.9 only)
                String versionUrl = "https://api.modrinth.com/v2/project/" + pack.projectId + "/version?game_versions=%5B%221.8.9%22%5D";
                HttpURLConnection conn = (HttpURLConnection) new URL(versionUrl).openConnection();
                conn.setRequestProperty("User-Agent", "CustomPvPClient/1.0");

                if (conn.getResponseCode() == 200) {
                    JsonArray versions = new JsonParser().parse(new InputStreamReader(conn.getInputStream())).getAsJsonArray();
                    if (versions.size() > 0) {
                        JsonObject latestVersion = versions.get(0).getAsJsonObject();
                        JsonArray files = latestVersion.getAsJsonArray("files");
                        if (files.size() > 0) {
                            String downloadUrl = files.get(0).getAsJsonObject().get("url").getAsString();
                            String fileName = files.get(0).getAsJsonObject().get("filename").getAsString();

                            File dest = new File(Minecraft.getMinecraft().getResourcePackRepository().getDirResourcepacks(), fileName);
                            
                            // 2. Download with progress
                            HttpURLConnection dlConn = (HttpURLConnection) new URL(downloadUrl).openConnection();
                            dlConn.setRequestProperty("User-Agent", "CustomPvPClient/1.0");
                            int fileLength = dlConn.getContentLength();

                            try (InputStream input = new BufferedInputStream(dlConn.getInputStream());
                                 OutputStream output = new FileOutputStream(dest)) {
                                byte[] data = new byte[1024];
                                long total = 0;
                                int count;
                                while ((count = input.read(data)) != -1) {
                                    total += count;
                                    if (fileLength > 0) {
                                        callback.onProgress((float) total / fileLength);
                                    }
                                    output.write(data, 0, count);
                                }
                            }

                            // 3. Refresh repository and UI
                            Minecraft.getMinecraft().addScheduledTask(() -> {
                                Minecraft.getMinecraft().getResourcePackRepository().updateRepositoryEntriesAll();
                                if (Minecraft.getMinecraft().currentScreen instanceof GuiScreenResourcePacks) {
                                    Minecraft.getMinecraft().currentScreen.initGui();
                                }
                                callback.onComplete();
                            });
                        }
                    } else {
                        callback.onError(new Exception("No versions found for 1.8.9"));
                    }
                } else {
                    callback.onError(new Exception("HTTP Error " + conn.getResponseCode()));
                }
            } catch (Exception e) {
                callback.onError(e);
            }
        });
    }
}
