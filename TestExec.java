import java.io.File;

public class TestExec {
    public static void main(String[] args) throws Exception {
        String script = "@echo off\r\n" +
                        "timeout /t 2 /nobreak > nul\r\n" +
                        "echo Finished\r\n" +
                        "del \"%~f0\"\r\n";
        File f = new File("testexec.bat");
        java.nio.file.Files.write(f.toPath(), script.getBytes());
        
        Runtime.getRuntime().exec("cmd /c start \"\" \"" + f.getAbsolutePath() + "\"");
        System.out.println("Spawned.");
    }
}
