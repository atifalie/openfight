package pk.pulsetag.ar;

import java.util.*;

class Test {
  public static void main(String[] args) {
    byte[] p = new byte[640 * 480];
    Random r = new Random(5);
    long t = System.nanoTime();
    int n = 0, good = 0, bad = 0;
    for (int rotation : new int[] {0, 90, 180, 270})
      for (int id = 0; id < Tag.ids.length; id++)
        for (int size = 4; size <= 22; size += 2)
          for (int a = -2; a <= 2; a++)
            for (int mirror = 0; mirror < 2; mirror++) {
              Arrays.fill(p, (byte) 220);
              for (int j = -100; j < 100; j++)
                for (int i = -100; i < 100; i++) {
                  double c = Math.cos(a * .12), s = Math.sin(a * .12);
                  int x = 3 - (int) Math.round(((j - 2) * c - (i + 2) * s) / size),
                      y = 3 + (int) Math.round(((i + 2) * c + (j - 2) * s) / size);
                  for (int k = 0; k < ((rotation + 270) % 360) / 90; k++) {
                    int old = x;
                    x = 6 - y;
                    y = old;
                  }
                  if (x >= 0
                      && x < 7
                      && y >= 0
                      && y < 7
                      && Tag.dark(mirror == 1 ? 6 - x : x, y, id))
                    p[(240 + j) * 640 + 320 + i] = (byte) (20 + r.nextInt(20));
                }
              if (mirror == 0) {
                n++;
                if (Tag.find(p, 640, 480, id, rotation)) good++;
              }
              int found = Tag.identify(p, 640, 480, rotation);
              if (found >= 0 && found != id) bad++;
            }
    System.out.println(
        good
            + "/"
            + n
            + " positive, "
            + bad
            + " wrong IDs incl mirrored; ms "
            + (System.nanoTime() - t) / 1e6);
    byte[] image = new byte[640 * 480 * 3 / 2];
    for (int id = 0; id < 3; id++) {
      Arrays.fill(image, (byte) 110);
      for (int i = 640 * 480; i < image.length; i += 2) {
        image[i] = (byte) (id == 0 ? 201 : 110);
        image[i + 1] = (byte) (id == 1 ? 205 : 110);
      }
      for (int target = 0; target < 2; target++)
        if (Tag.color(image, 640, 480, target) != (target == id)) throw new AssertionError();
    }
    Arrays.fill(image, (byte) 110);
    for (int y = 226; y < 254; y += 2)
      for (int x = 306; x < 334; x += 2) image[640 * 480 + (y / 2) * 640 + x] = (byte) 202;
    if (!Tag.color(image, 640, 480, 0)) throw new AssertionError("centered red patch");
    image[640 * 480 + 120 * 640 + 320] = (byte) 110;
    if (Tag.color(image, 640, 480, 0)) throw new AssertionError("empty center");
    System.out.println("8 color cases passed");
    if (bad > 0 || good != n) throw new AssertionError();
  }
}
