import java.io.*;
import java.nio.file.*;
import java.util.zip.*;

public class ComputeChecksum {
    public static void main(String[] args) throws Exception {
        byte[] content = Files.readAllBytes(Paths.get(args[0]));
        String normalized = new String(content, "UTF-8").replace("\r\n", "\n").replace("\r", "\n");
        byte[] bytes = normalized.getBytes("UTF-8");
        CRC32 crc = new CRC32();
        crc.update(bytes);
        long value = crc.getValue();
        int signed;
        if ((value & 0x80000000L) != 0) {
            signed = (int)(-((value ^ 0xFFFFFFFFL) & 0xFFFFFFFFL) - 1);
        } else {
            signed = (int) value;
        }
        System.out.println("Checksum: " + signed);
    }
}
