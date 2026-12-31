package app.maimonav;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * A picture in its 32 commonest colours. Android writes 32 bits a pixel, several times the size, and
 * the way to a band is slow. No Android classes, so it can be tested on a PC.
 */
final class Png {
    private static final int COLOURS = 32;

    private Png() {}

    static byte[] of(int[] argb, int w, int h) {
        Map<Integer, Integer> counts = new HashMap<>();
        for (int c : argb) {
            counts.merge(c & 0xF0F0F0, 1, Integer::sum);
        }
        List<Integer> palette = new ArrayList<>(counts.keySet());
        palette.sort((a, b) -> counts.get(b) - counts.get(a));
        palette = palette.subList(0, Math.min(COLOURS, palette.size()));
        Map<Integer, Integer> nearest = new HashMap<>();
        byte[] rows = new byte[h * (1 + w)];
        int at = 0;
        for (int y = 0; y < h; y++) {
            // The filter byte of each row stays 0.
            at++;
            for (int x = 0; x < w; x++) {
                int c = argb[y * w + x] & 0xF0F0F0;
                Integer i = nearest.get(c);
                if (i == null) {
                    i = nearest(palette, c);
                    nearest.put(c, i);
                }
                rows[at + x] = (byte) (int) i;
            }
            at += w;
        }
        byte[] colours = new byte[palette.size() * 3];
        for (int i = 0; i < palette.size(); i++) {
            // 0xF0 back to full white.
            int c = palette.get(i) | palette.get(i) >> 4;
            colours[i * 3] = (byte) (c >> 16);
            colours[i * 3 + 1] = (byte) (c >> 8);
            colours[i * 3 + 2] = (byte) c;
        }
        try {
            ByteArrayOutputStream packed = new ByteArrayOutputStream();
            try (DeflaterOutputStream z = new DeflaterOutputStream(packed, new Deflater(Deflater.BEST_COMPRESSION))) {
                z.write(rows);
            }
            ByteArrayOutputStream head = new ByteArrayOutputStream();
            DataOutputStream d = new DataOutputStream(head);
            d.writeInt(w);
            d.writeInt(h);
            // 8 bits, palette, and the only compression, filter and interlace there are.
            d.write(new byte[] {8, 3, 0, 0, 0});
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(new byte[] {(byte) 137, 'P', 'N', 'G', 13, 10, 26, 10});
            chunk(out, "IHDR", head.toByteArray());
            chunk(out, "PLTE", colours);
            chunk(out, "IDAT", packed.toByteArray());
            chunk(out, "IEND", new byte[0]);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int nearest(List<Integer> palette, int c) {
        int best = 0, least = Integer.MAX_VALUE;
        for (int i = 0; i < palette.size(); i++) {
            int p = palette.get(i), off = 0;
            for (int shift = 0; shift <= 16; shift += 8) {
                int d = (p >> shift & 255) - (c >> shift & 255);
                off += d * d;
            }
            if (off < least) {
                least = off;
                best = i;
            }
        }
        return best;
    }

    private static void chunk(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
        byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(data);
        DataOutputStream d = new DataOutputStream(out);
        d.writeInt(data.length);
        d.write(name);
        d.write(data);
        d.writeInt((int) crc.getValue());
    }
}
