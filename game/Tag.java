package pk.pulsetag.ar;

public final class Tag {
  static final String[] ids = {
    "110010100",
    "101111010",
    "000101011",
    "001000110",
    "000001111",
    "000011110",
    "000111001",
    "001100011"
  };

  static boolean dark(int x, int y, int id) {
    if (x == 0 || y == 0 || x == 6 || y == 6) return true;
    return x >= 2 && x <= 4 && y >= 2 && y <= 4 && ids[id].charAt((y - 2) * 3 + x - 2) == '1';
  }

  static boolean find(byte[] pixels, int w, int h, int id) {
    return find(pixels, w, h, id, 90);
  }

  static boolean find(byte[] pixels, int w, int h, int id, int rotation) {
    return identify(pixels, w, h, rotation) == id;
  }

  static final int[] codes = new int[512];

  static {
    for (int i = 0; i < ids.length; i++) codes[Integer.parseInt(ids[i], 2)] = i + 1;
  }

  static int identify(byte[] pixels, int w, int h, int rotation) {
    for (float size = 3; size < h / 8.6f; size *= 1.085f) {
      for (int a = -2; a <= 2; a++) {
        double angle = a * .14;
        float c = (float) Math.cos(angle) * size, s = (float) Math.sin(angle) * size;
        int step = Math.max(1, (int) (size * .39));
        for (int j = -3; j <= 3; j++)
          for (int i = -3; i <= 3; i++) {
            int cx = w / 2 + i * step, cy = h / 2 + j * step;
            if (cx < 4 * (Math.abs(c) + Math.abs(s)) || cy < 4 * (Math.abs(c) + Math.abs(s)))
              continue;
            int min = 255, max = 0;
            for (int k = -3; k <= 3; k++) {
              int v = pixels[(cy + Math.round(k * c)) * w + cx - Math.round(k * s)] & 255;
              min = Math.min(min, v);
              max = Math.max(max, v);
            }
            if (max - min < 55) continue;
            int th = (min + max) / 2;
            boolean ok = true;
            int bits = 0;
            outer:
            for (int y = -3; y <= 3; y++)
              for (int x = -3; x <= 3; x++) {
                int v =
                    pixels[(cy + Math.round(x * s + y * c)) * w + cx + Math.round(x * c - y * s)]
                        & 255;
                int xx = rotation == 90 ? -y : rotation == 270 ? y : rotation == 180 ? -x : x,
                    yy = rotation == 90 ? x : rotation == 270 ? -x : rotation == 180 ? -y : y;
                if (Math.abs(xx) <= 1 && Math.abs(yy) <= 1) {
                  if (v < th) bits |= 1 << (8 - ((yy + 1) * 3 + xx + 1));
                } else if ((v < th) != (Math.abs(xx) == 3 || Math.abs(yy) == 3)) {
                  ok = false;
                  break outer;
                }
              }
            if (ok && codes[bits] != 0) return codes[bits] - 1;
          }
      }
    }
    return -1;
  }

  static boolean color(byte[] frame, int w, int h, int id) {
    int n = 0, pass = 0;
    int radius = Math.max(6, h / 46);
    for (int y = h / 2 - radius; y < h / 2 + radius; y += 2)
      for (int x = w / 2 - radius; x < w / 2 + radius; x += 2) {
        int uv = w * h + (y / 2) * w + (x & ~1);
        int v = (frame[uv] & 255) - 128,
            u = (frame[uv + 1] & 255) - 128,
            l = frame[y * w + x] & 255;
        n++;
        boolean match =
            l > 30 && l < 232 && (id == 0 ? v > 32 && v - u > 42 : u > 29 && u - v > 35);
        if (match) pass++;
        else if (Math.abs(x - w / 2) <= 1 && Math.abs(y - h / 2) <= 1) return false;
      }
    return n > 0 && pass * 10 > n * 7;
  }
}
