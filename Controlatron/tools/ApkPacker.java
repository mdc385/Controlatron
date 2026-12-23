import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Rebuild an APK so native libraries and classes.dex are STORED (method 0),
 *  while resources keep normal deflate compression. */
public final class ApkPacker {
    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            System.err.println("usage: ApkPacker <base.apk> <out.apk> <extra-dir>");
            System.exit(2);
        }
        File in = new File(args[0]);
        File out = new File(args[1]);
        Path extra = Paths.get(args[2]).toAbsolutePath().normalize();
        Set<String> written = new HashSet<>();

        try (ZipFile zin = new ZipFile(in);
             ZipOutputStream zout = new ZipOutputStream(
                     new BufferedOutputStream(new FileOutputStream(out)))) {
            Enumeration<? extends ZipEntry> en = zin.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                String name = e.getName();
                if (name.equals("classes.dex") || name.startsWith("lib/")) continue;
                boolean store = name.equals("resources.arsc");
                copy(zin.getInputStream(e), zout, name, store);
                written.add(name);
            }
            if (Files.isDirectory(extra)) {
                List<Path> files = new ArrayList<>();
                try (DirectoryStream<Path> ds = Files.newDirectoryStream(extra)) {
                    for (Path p : ds) collect(p, files);
                }
                for (Path p : files) {
                    String name = extra.relativize(p).toString().replace('\\', '/');
                    if (written.contains(name)) continue;
                    boolean store = name.endsWith(".so");
                    try (InputStream is = Files.newInputStream(p)) {
                        copy(is, zout, name, store);
                    }
                    written.add(name);
                }
            }
        }
    }

    private static void collect(Path p, List<Path> out) throws IOException {
        if (Files.isDirectory(p)) {
            try (DirectoryStream<Path> ds = Files.newDirectoryStream(p)) {
                for (Path child : ds) collect(child, out);
            }
        } else {
            out.add(p);
        }
    }

    private static void copy(InputStream is, ZipOutputStream zout, String name,
                             boolean store) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        if (store) {
            byte[] data = readAll(is);
            CRC32 crc = new CRC32();
            crc.update(data);
            entry.setMethod(ZipEntry.STORED);
            entry.setSize(data.length);
            entry.setCompressedSize(data.length);
            entry.setCrc(crc.getValue());
            zout.putNextEntry(entry);
            zout.write(data);
        } else {
            zout.putNextEntry(entry);
            byte[] buf = new byte[65536];
            int n;
            while ((n = is.read(buf)) > 0) zout.write(buf, 0, n);
        }
        zout.closeEntry();
    }

    private static byte[] readAll(InputStream is) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }
}
