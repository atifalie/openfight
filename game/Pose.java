package pk.pulsetag.ar;

import java.nio.ByteBuffer;

final class Pose {
  static final int SIZE = 192, MISS = 0, BODY = 1, HEAD = 2;

  static byte rgb(int v) {
    return (byte) Math.max(0, Math.min(255, v >> 8));
  }

  // A centered, square crop shares the center of the preview's aspect-fill transform.
  static void input(byte[] nv, int w, int h, int rotation, ByteBuffer dst) {
    int side = Math.min(w, h), left = (w - side) / 2, top = (h - side) / 2;
    ((java.nio.Buffer) dst).clear();
    for (int row = 0; row < SIZE; row++) {
      int y = (2 * row + 1) * side / (2 * SIZE);
      for (int col = 0; col < SIZE; col++) {
        int x = (2 * col + 1) * side / (2 * SIZE);
        int u =
            left
                + (rotation == 90
                    ? y
                    : rotation == 180 ? side - 1 - x : rotation == 270 ? side - 1 - y : x);
        int v =
            top
                + (rotation == 90
                    ? side - 1 - x
                    : rotation == 180 ? side - 1 - y : rotation == 270 ? x : y);
        int k = w * h + (v / 2) * w + (u & ~1);
        int a = 298 * Math.max(0, (nv[v * w + u] & 255) - 16) + 128,
            b = (nv[k] & 255) - 128,
            c = (nv[k + 1] & 255) - 128;
        dst.put(rgb(a + 409 * b)).put(rgb(a - 100 * c - 208 * b)).put(rgb(a + 516 * c));
      }
    }
    ((java.nio.Buffer) dst).rewind();
  }

  static boolean good(float[] p) {
    return p[2] >= .35f && p[0] > 0 && p[0] < 1 && p[1] > 0 && p[1] < 1;
  }

  static int zone(float[][] p) {
    float[] l = p[5], r = p[6], nose = p[0], lh = p[11], rh = p[12];
    if (!good(l) || !good(r)) return MISS;
    float width = (float) Math.hypot(l[1] - r[1], l[0] - r[0]),
        x = (l[1] + r[1]) * .5f,
        y = (l[0] + r[0]) * .5f;
    if (width < .075f || width > .92f || Math.abs(l[0] - r[0]) > .65f * width) return MISS;
    if (good(nose)
        && (good(p[1]) || good(p[2]))
        && nose[0] < y - .12f * width
        && Math.abs(nose[1] - x) < .6f * width) {
      float dx = (.5f - nose[1]) / (.25f * width), dy = (.5f - nose[0]) / (.33f * width);
      if (dx * dx + dy * dy <= 1) return HEAD;
    }
    boolean hips = good(lh) && good(rh);
    if (!hips && !good(nose)) return MISS;
    float bottom = hips ? (lh[0] + rh[0]) * .5f : y + .85f * width;
    if (bottom <= y + .3f * width || .5f < y - .06f * width || .5f > bottom) return MISS;
    float t = Math.max(0, (.5f - y) / (bottom - y));
    float center = hips ? x + ((lh[1] + rh[1]) * .5f - x) * t : x;
    float half =
        hips ? (.48f * width * (1 - t) + Math.abs(lh[1] - rh[1]) * .54f * t) : .44f * width;
    return Math.abs(.5f - center) <= half ? BODY : MISS;
  }
}
