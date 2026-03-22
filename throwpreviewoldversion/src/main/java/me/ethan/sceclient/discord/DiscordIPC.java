package me.ethan.sceclient.discord;

import com.jagrosh.discordipc.IPCClient;
import com.jagrosh.discordipc.IPCListener;
import com.jagrosh.discordipc.entities.RichPresence;
import com.jagrosh.discordipc.exceptions.NoDiscordClientException;
import me.ethan.sceclient.features.SettingsManager;
import net.minecraft.client.Minecraft;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public class DiscordIPC {
    private static IPCClient client;
    private static long startTimestamp = 0;
    private static boolean isRunning = false;

    public static void init() {
        client = new IPCClient(1482203156543967242L); 

        client.setListener(new IPCListener() {
            @Override
            public void onReady(IPCClient client) {
                startTimestamp = System.currentTimeMillis() / 1000;
                isRunning = true;
                startUpdaterThread();
            }
        });

        try {
            client.connect();
        } catch (NoDiscordClientException | RuntimeException e) {
            // Bắt lỗi pipe để không báo đỏ console khi người dùng không bật Discord
            System.out.println("[SCE Client] Discord IPC: Discord is not running.");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void startUpdaterThread() {
        Thread thread = new Thread(() -> {
            while (isRunning) {
                try {
                    if (isRunning && !SettingsManager.INSTANCE.discordRPC.getBoolean()) {
                         // Simple way to "clear" presence on Discord is to send nothing or shutdown
                         // For now, we just skip updating if disabled.
                    } else {
                        updatePresence();
                    }
                    Thread.sleep(2000); // Cập nhật mỗi 2 giây
                } catch (InterruptedException ignored) {}
            }
        }, "Discord-RPC");
        thread.setDaemon(true);
        thread.start();
    }

    private static void updatePresence() {
        if (!SettingsManager.INSTANCE.discordRPC.getBoolean()) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) return;

        String details = "In The Main Menu";
        String state = "Preparing for battle";
        String largeImageKey = "logo";
        String largeImageText = "S.C.E Client 1.8.9";
        String smallImageKey = "";
        String smallImageText = "";

        // 1. Kiểm tra trạng thái Thế Giới / Server
        if (mc.theWorld != null) {
            if (mc.isSingleplayer()) {
                details = "Playing Singleplayer";
                state = "World: " + (mc.getIntegratedServer() != null ? mc.getIntegratedServer().getWorldName() : "Unknown");
            } else if (mc.getCurrentServerData() != null) {
                boolean showServer = SettingsManager.INSTANCE.discordRPCShowServer.getBoolean();
                String ip = mc.getCurrentServerData().serverIP;
                details = "Playing Multiplayer";
                state = showServer ? "IP: " + ip : "Protecting Privacy";
                
                // Lấy Logo của Server Minecraft thông qua API bên thứ 3
                largeImageKey = "logo"; // Reset to client logo if not showing server
                largeImageText = "S.C.E Client 1.8.9";

                if (showServer) {
                    largeImageKey = "https://api.mcsrvstat.us/icon/" + ip;
                    largeImageText = "Server: " + ip;
                }
            }
        }

        // 2. Lấy thông tin In-Game Name và Đầu của Player (Avatar)
        if (mc.getSession() != null && SettingsManager.INSTANCE.discordRPCShowName.getBoolean()) {
            String username = mc.getSession().getUsername();
            smallImageText = "IGN: " + username;
            
            // Dùng Minotar API để lấy avatar 3D của Player hiển thị vào ô ảnh nhỏ
            smallImageKey = "https://minotar.net/helm/" + username + "/100.png";
        }

        // 3. Build & Gửi lên Discord
        RichPresence.Builder builder = new RichPresence.Builder()
                .setDetails(details)
                .setState(state)
                .setLargeImage(largeImageKey, largeImageText)
                .setStartTimestamp(OffsetDateTime.ofInstant(Instant.ofEpochSecond(startTimestamp), ZoneId.systemDefault()));

        if (!smallImageKey.isEmpty()) {
            builder.setSmallImage(smallImageKey, smallImageText);
        }

        client.sendRichPresence(builder.build());
    }

    public static void shutdown() {
        isRunning = false;
        if (client != null) {
            try {
                client.close();
            } catch (IllegalStateException e) {
                // IPCClient was never successfully connected (Discord not running) — safe to ignore
                System.out.println("[SCE Client] Discord IPC: skipping close (was not connected).");
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}
