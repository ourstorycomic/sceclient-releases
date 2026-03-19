package me.ethan.sceclient.voice.vivox;

import com.sun.jna.Library;
import com.sun.jna.Native;

/**
 * JNA bindings for the native Vivox bridge DLL (sce_vivox_bridge).
 */
public interface VivoxBridge extends Library {
    // JNA (older versions) use loadLibrary, not Native.load.
    VivoxBridge INSTANCE = (VivoxBridge) Native.loadLibrary("sce_vivox_bridge", VivoxBridge.class);

    // Lifecycle
    int sce_vivox_init(String acctMgmtServer);
    int sce_vivox_login(String userUri, String displayName, String accessToken);
    int sce_vivox_join_channel(String channelUri, String accessToken);

    // Local audio controls
    int sce_vivox_set_mute(int muted);

    // 3D positional audio
    int sce_vivox_set_3d_position(
            double posX, double posY, double posZ,
            double atX, double atY, double atZ
    );

    void sce_vivox_shutdown();
}

