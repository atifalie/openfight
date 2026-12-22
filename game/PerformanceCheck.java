package pk.pulsetag.ar;

import java.util.*;

class PerformanceCheck {
  public static void main(String[] args) {
    List<int[]> all =
        Arrays.asList(
            new int[] {15000, 30000},
            new int[] {30000, 30000},
            new int[] {15000, 60000},
            new int[] {60000, 60000},
            new int[] {120000, 120000});
    if (Performance.range(all, 60)[0] != 60000
        || Performance.range(all, 30)[0] != 30000
        || Performance.range(all.subList(0, 2), 60)[0] != 30000
        || Performance.range(all.subList(0, 1), 60)[1] != 30000
        || Performance.range(null, 60) != null) throw new AssertionError("FPS selection");
    if (Performance.sizeCost(1280, 720, 1280) >= Performance.sizeCost(1280, 960, 1280))
      throw new AssertionError("aspect");
    if (!Performance.slow(20, 3, 1280)
        || Performance.slow(29, 5, 960)
        || Performance.slow(19, 8, 640)
        || Performance.slow(20, 1, 960)) throw new AssertionError("adaptive preview");
    if (Performance.cap(false, 0) != 60
        || Performance.cap(false, 2) != 30
        || Performance.cap(true, 0) != 30
        || Performance.height(3, false, 3) != 600
        || Performance.height(3, false, 0) != 1080) throw new AssertionError("power limits");
    System.out.println("FPS selection, aspect, slow preview fallback and power limits passed");
  }
}
