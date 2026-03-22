package me.ethan.sceclient.gui.resourcepack;

import com.google.gson.annotations.SerializedName;

/**
 * Data model for Modrinth search hits.
 */
public class ModrinthPack {
    @SerializedName("project_id")
    public String projectId;
    
    public String title;
    
    public String author;
    
    public String description;
    
    @SerializedName("icon_url")
    public String iconUrl;

    // Helper for display
    public String getDisplayName() {
        return title != null ? title : "Unknown Pack";
    }

    public String getDisplayAuthor() {
        return author != null ? "by " + author : "by Unknown";
    }
}
