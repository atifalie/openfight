package pk.pulsetag.ar;

import java.nio.ByteBuffer;
import java.util.Arrays;

// Only the medians of six small clothing patches leave the device. No face samples.
final class TeamLook {
  static final int LENGTH = 18;

  static byte[] sample(ByteBuffer rgb, float[][] p) {
    float[] a = p[5], b = p[6];
    if (!Pose.good(a) || !Pose.good(b)) return null;
    float width = Math.abs(a[1] - b[1]), x = (a[1] + b[1]) / 2, y = (a[0] + b[0]) / 2;
    if (width < .115f || width > .78f || Math.abs(a[0] - b[0]) > .55f * width) return null;
    boolean hips = Pose.good(p[11]) && Pose.good(p[12]);
    float bottom = hips ? (p[11][0] + p[12][0]) / 2 : y + width * 1.4f;
    float bx = hips ? (p[11][1] + p[12][1]) / 2 : x;
    if (bottom < y + .55f * width) return null;
    byte[] out = new byte[LENGTH];
    int[] values = new int[25];
    for (int i = 0; i < 6; i++) {
      float t = i < 3 ? .23f : .53f;
      float cy = y + (bottom - y) * t, cx = x + (bx - x) * t + (i % 3 - 1) * .255f * width;
      float step = width * .038f;
      if (cy + 2 * step >= 1 || cx - 2 * step < 0 || cx + 2 * step >= 1) return null;
      for (int c = 0; c < 3; c++) {
        int n = 0;
        for (int dy = -2; dy <= 2; dy++)
          for (int dx = -2; dx <= 2; dx++) {
            int u = (int) ((cx + dx * step) * 192), v = (int) ((cy + dy * step) * 192);
            values[n++] = rgb.get((v * 192 + u) * 3 + c) & 255;
          }
        Arrays.sort(values);
        out[3 * i + c] = (byte) values[12];
      }
    }
    return out;
  }

  static double distance(byte[] a, byte[] b) {
    double sum = 0;
    for (int i = 0; i < LENGTH; i += 3) {
      int r = (a[i] & 255) - (b[i] & 255),
          g = (a[i + 1] & 255) - (b[i + 1] & 255),
          blue = (a[i + 2] & 255) - (b[i + 2] & 255);
      double mean = (r + g + blue) / 3.0;
      sum +=
          Math.min(
              95,
              Math.abs(mean) * .65
                  + (Math.abs(r - mean) + Math.abs(g - mean) + Math.abs(blue - mean)) * .55);
    }
    return sum / 6;
  }

  static int match(byte[] sample, Squad.State s) {
    if (sample == null) return -1;
    double[] best = {Double.MAX_VALUE, Double.MAX_VALUE};
    int[] id = {-1, -1};
    for (int i = 0; i < s.capacity(); i++) {
      if (i == s.self) continue;
      if (s.looks[i] == null) return -1;
      double d = distance(sample, s.looks[i]);
      if (d < best[i % 2]) {
        best[i % 2] = d;
        id[i % 2] = i;
      }
    }
    int side = best[0] < best[1] ? 0 : 1;
    if (best[side] > 29 || best[1 - side] - best[side] < 10) return -1;
    return id[side];
  }

  static final class Scan {
    private byte[] first;
    private final int[] sum = new int[LENGTH];
    volatile int count;

    byte[] add(byte[] next) {
      if (next == null || first == null || distance(first, next) > 19) {
        first = next;
        count = 0;
        Arrays.fill(sum, 0);
      }
      if (next == null) return null;
      for (int i = 0; i < LENGTH; i++) sum[i] += next[i] & 255;
      if (++count < 6) return null;
      byte[] result = new byte[LENGTH];
      for (int i = 0; i < LENGTH; i++) result[i] = (byte) (sum[i] / count);
      return result;
    }
  }
}
