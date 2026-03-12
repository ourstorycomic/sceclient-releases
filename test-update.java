// Test script để kiểm tra auto-update
import me.ethan.sceclient.updater.UpdateChecker;

public class TestUpdate {
    public static void main(String[] args) {
        UpdateChecker checker = new UpdateChecker();
        checker.checkForUpdates();
        
        System.out.println("Update available: " + checker.isUpdateAvailable());
        System.out.println("Latest version: " + checker.getLatestVersion());
        System.out.println("Download URL: " + checker.getDownloadUrl());
        System.out.println("Changelog: " + checker.getChangelog());
    }
}