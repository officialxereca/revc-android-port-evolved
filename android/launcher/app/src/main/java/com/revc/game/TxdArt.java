package com.revc.game;

import android.graphics.Bitmap;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Reads the first picture of a PC RenderWare TXD: the player's own loading screens. */
final class TxdArt {
    static Bitmap load(File file) {
        try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            if (in.length() > 20_000_000 || in.length() < 160) return null;
            byte[] bytes = new byte[(int) in.length()];
            in.readFully(bytes);
            return decode(ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN));
        } catch (Exception e) {
            return null; // unreadable or unsupported picture: the launcher keeps its plain background
        }
    }

    private static int rgb565(int c) {
        return 0xFF000000 | ((c >> 11) * 255 / 31) << 16 | (((c >> 5) & 63) * 255 / 63) << 8 | ((c & 31) * 255 / 31);
    }

    private static int mix(int a, int b, int wa, int wb) {
        int r = (((a >> 16) & 255) * wa + ((b >> 16) & 255) * wb) / (wa + wb);
        int g = (((a >> 8) & 255) * wa + ((b >> 8) & 255) * wb) / (wa + wb);
        int bl = ((a & 255) * wa + (b & 255) * wb) / (wa + wb);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    private static Bitmap decode(ByteBuffer d) {
        if (d.getInt(0) != 0x16 || d.getInt(12) != 1) return null;
        int o = 24 + d.getInt(16);
        if (d.getInt(o) != 0x15 || d.getInt(o + 12) != 1) return null;
        int s = o + 24;
        int platform = d.getInt(s), format = d.getInt(s + 72), extra = d.getInt(s + 76);
        int w = d.getShort(s + 80) & 0xFFFF, h = d.getShort(s + 82) & 0xFFFF;
        int depth = d.get(s + 84) & 255, comp = d.get(s + 87) & 255, dxt = 0;
        if ((platform != 8 && platform != 9) || w == 0 || h == 0 || w > 2048 || h > 2048) return null;
        if (platform == 8) dxt = comp;
        else if ((comp & 8) != 0) dxt = extra == 0x31545844 ? 1 : extra == 0x33545844 ? 3 : -1;
        if (dxt != 0 && dxt != 1 && dxt != 3) return null;
        int p = s + 88, palette = -1;
        if ((format & 0x2000) != 0) { palette = p; p += 1024; }
        else if ((format & 0x4000) != 0) { palette = p; p += 128; }
        p += 4; // data size
        int[] px = new int[w * h];
        if (dxt != 0) {
            int[] c = new int[4];
            for (int by = 0; by < h; by += 4) {
                for (int bx = 0; bx < w; bx += 4) {
                    if (dxt == 3) p += 8;
                    int c0 = d.getShort(p) & 0xFFFF, c1 = d.getShort(p + 2) & 0xFFFF, bits = d.getInt(p + 4);
                    p += 8;
                    c[0] = rgb565(c0);
                    c[1] = rgb565(c1);
                    boolean four = c0 > c1 || dxt == 3;
                    c[2] = four ? mix(c[0], c[1], 2, 1) : mix(c[0], c[1], 1, 1);
                    c[3] = four ? mix(c[0], c[1], 1, 2) : 0xFF000000;
                    for (int i = 0; i < 16; i++) {
                        int x = bx + i % 4, y = by + i / 4;
                        if (x < w && y < h) px[y * w + x] = c[(bits >>> (2 * i)) & 3];
                    }
                }
            }
        } else {
            for (int i = 0; i < w * h; i++) {
                if (palette >= 0) {
                    int index = d.get(p + i) & ((format & 0x4000) != 0 ? 31 : 255);
                    int e = palette + 4 * index;
                    px[i] = 0xFF000000 | (d.get(e) & 255) << 16 | (d.get(e + 1) & 255) << 8 | (d.get(e + 2) & 255);
                } else if (depth == 32) {
                    px[i] = 0xFF000000 | (d.getInt(p + i * 4) & 0xFFFFFF);
                } else if (depth == 16) {
                    int v = d.getShort(p + i * 2) & 0xFFFF;
                    px[i] = (format & 0xF00) == 0x200 ? rgb565(v)
                            : 0xFF000000 | (((v >> 10) & 31) * 255 / 31) << 16 | (((v >> 5) & 31) * 255 / 31) << 8 | ((v & 31) * 255 / 31);
                } else {
                    return null;
                }
            }
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }
}
