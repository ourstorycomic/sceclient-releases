package me.ethan.sceclient.network;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.ethan.sceclient.Client;
import me.ethan.sceclient.cosmetics.CosmeticManager;
import org.java_websocket.client.*;
import java.net.*;
import org.java_websocket.handshake.*;

public class ClientConnection extends WebSocketClient
{
    public ClientConnection(final URI serverUri) {
        super(serverUri);
    }
    
    public void onOpen(final ServerHandshake handshakedata) {
        this.send("I am connected!");
        Client.info("Connected to server successfully!", new Object[0]);
        // Announce our own cosmetic selections to the server so other clients get them
        CosmeticManager.INSTANCE.broadcastCosmetics();
    }
    
    public void onMessage(final String message) {
        try {
            JsonObject json = new JsonParser().parse(message).getAsJsonObject();
            if (json.has("type") && "cosmetics".equals(json.get("type").getAsString())) {
                CosmeticManager.INSTANCE.handleIncomingCosmetics(json);
                return;
            }
        } catch (Exception ignored) {}
        Client.info("I got this: " + message, new Object[0]);
    }
    
    public void onClose(final int code, final String reason, final boolean remote) {
    }
    
    public void onError(final Exception ex) {
    }
}
