package pk.pulsetag.ar;

import java.nio.ByteBuffer;
import java.util.Arrays;

class TeamLookCheck {
  static void check(boolean ok) {
    if (!ok) throw new AssertionError();
  }

  static byte[] flat(int r, int g, int b) {
    byte[] data = new byte[TeamLook.LENGTH];
    for (int i = 0; i < data.length; i += 3) {
      data[i] = (byte) r;
      data[i + 1] = (byte) g;
      data[i + 2] = (byte) b;
    }
    return data;
  }

  public static void main(String[] args) {
    Squad.State s = new Squad.State(2, Squad.AI);
    for (int i = 0; i < 4; i++) s.names[i] = "P" + i;
    byte[] a = flat(28, 32, 36), b = flat(176, 160, 40), c = flat(40, 136, 80);
    s.looks[1] = a;
    s.looks[2] = b;
    s.looks[3] = c;
    check(TeamLook.match(flat(36, 41, 44), s) == 1);
    check(TeamLook.match(b, s) == 2 && !s.enemy(0, 2));
    check(TeamLook.match(c, s) == 3);
    check(TeamLook.match(flat(189, 39, 169), s) == -1);
    s.looks[2] = flat(32, 36, 40);
    check(TeamLook.match(a, s) == -1);
    TeamLook.Scan scan = new TeamLook.Scan();
    for (int i = 0; i < 4; i++) check(scan.add(a) == null);
    for (int i = 0; i < 5; i++) check(scan.add(c) == null);
    check(Arrays.equals(scan.add(c), c));
    float[][] p = new float[17][3];
    p[5] = new float[] {.36f, .66f, .8f};
    p[6] = new float[] {.36f, .34f, .7f};
    ByteBuffer image = ByteBuffer.allocate(192 * 192 * 3);
    Arrays.fill(image.array(), (byte) 85);
    check(Arrays.equals(TeamLook.sample(image, p), flat(85, 85, 85)));
    p[6][2] = 0;
    check(TeamLook.sample(image, p) == null);
    System.out.println("Clothing samples, uncertain matches, low confidence and scan reset passed");
  }
}
