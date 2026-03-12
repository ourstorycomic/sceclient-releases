import java.net.URI;
import java.io.File;

public class Test {
    public static void main(String[] args) throws Exception {
        URI codeLocation = new URI("jar:file:/C:/Users/PHUONG/AppData/Roaming/.minecraft/versions/SCE%20Client/SCE%20Client.jar!/me/ethan/");
        String spec = codeLocation.getSchemeSpecificPart();
        System.out.println("spec: " + spec);
        if (spec.startsWith("file:")) spec = spec.substring(5);
        int exclam = spec.indexOf('!');
        if (exclam != -1) {
            spec = spec.substring(0, exclam);
        }
        System.out.println("after strip: " + spec);
        String currentJar = new java.io.File(spec).getAbsolutePath();
        System.out.println("Result: " + currentJar);
        
        // Let's test URLDecoder as an alternative
        String decoded = java.net.URLDecoder.decode(spec, "UTF-8");
        System.out.println("Decoded: " + new java.io.File(decoded).getAbsolutePath());
    }
}
