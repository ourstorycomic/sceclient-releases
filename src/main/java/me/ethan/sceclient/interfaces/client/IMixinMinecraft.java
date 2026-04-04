package me.ethan.sceclient.interfaces.client;

import net.minecraft.network.NetworkManager;

public interface IMixinMinecraft {
    void setMyNetworkManager(NetworkManager nm);
    NetworkManager getMyNetworkManager();
}
