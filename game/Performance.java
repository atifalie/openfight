package pk.pulsetag.ar;

import java.util.List;

final class Performance {
  static final String[] names = {"LOW", "MEDIUM", "HIGH", "ULTRA"};
  static final int[] widths = {640, 960, 1280, 1920};
  static final int[] renderHeights = {440, 600, 800, 1080};

  static int[] range(List<int[]> ranges, int target) {
    if (ranges == null) return null;
    int[] best = null;
    long min = Long.MAX_VALUE;
    for (int[] a : ranges) {
      if (a == null || a.length != 2 || a[0] <= 0 || a[1] < a[0] || a[1] > 60000) continue;
      int wanted = target * 1000;
      if (a[0] > wanted) continue;
      long score =
          Math.abs(a[1] - wanted) * 6L + Math.abs(a[0] - wanted) + (a[1] > wanted ? 500000 : 0);
      if (score < min) {
        min = score;
        best = a;
      }
    }
    return best;
  }

  static int sizeCost(int w, int h, int desired) {
    return Math.abs(w - desired) + Math.abs(w * 9 - h * 16) / 12 + (w > desired * 1.5 ? 1000 : 0);
  }

  static boolean slow(int fps, int elapsedSeconds, int width) {
    return width > 640 && elapsedSeconds >= 3 && fps > 0 && fps < 24;
  }

  static int cap(boolean saver, int thermal) {
    return saver || thermal >= 2 ? 30 : 60;
  }

  static int height(int quality, boolean saver, int thermal) {
    return renderHeights[saver || thermal >= 2 ? Math.min(quality, 1) : quality];
  }
}
