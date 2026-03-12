import java.io.*;

public class TestLock {
    public static void main(String[] args) throws Exception {
        // Create a file and lock it by keeping a stream open
        File f = new File("locktest.txt");
        FileOutputStream fos = new FileOutputStream(f);
        fos.write("test".getBytes());
        // do not close fos!

        // Create a batch script that tries to overwrite it 3 times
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

        // Run it with start
        Runtime.getRuntime().exec("cmd /c start /wait \"\" \"" + bat.getAbsolutePath() + "\"");

        // Release the lock AFTER it finishes or fails
        fos.close();
        System.out.println("Java done.");
    }
}
