import java.nio.file.*;
public class W {
    public static void main(String[] a) throws Exception {
        Files.writeString(Paths.get(a[0]), a[1], java.nio.charset.StandardCharsets.UTF_8);
    }
}
