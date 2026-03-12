import java.io.*;

public class TestLock2 {
    public static void main(String[] args) throws Exception {
        File f = new File("locktest.txt");
        FileOutputStream fos = new FileOutputStream(f);
        fos.write("test".getBytes());
        // Do NOT close fos, to simulate a file still open when JVM exits
        
        String script = "@echo off\r\n" +
                        "echo Trying to overwrite...\r\n" +
                        "set \"retry=0\"\r\n" +
                        ":loop\r\n" +
                        "timeout /t 1 /nobreak > nul\r\n" +
                        "copy /Y null.txt locktest.txt > nul\r\n" +
                        "if %errorlevel% equ 0 goto success\r\n" +
                        "set /a retry+=1\r\n" +
                        "if %retry% geq 5 goto fail\r\n" +
                        "goto loop\r\n" +
                        ":success\r\n" +
                        "echo Success!\r\n" +
                        "exit\r\n" +
                        ":fail\r\n" +
                        "echo Failed!\r\n" +
                        "exit\r\n";
        File bat = new File("testlock.bat");
        File nullFile = new File("null.txt");
        nullFile.createNewFile();
        java.nio.file.Files.write(bat.toPath(), script.getBytes());

        // Run WITHOUT wait
        Runtime.getRuntime().exec("cmd /c start \"\" \"" + bat.getAbsolutePath() + "\"");

        // Exit immediately!
        System.exit(0);
    }
}
