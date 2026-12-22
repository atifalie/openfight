package pk.pulsetag.ar;

import java.nio.ByteBuffer;
import java.util.Arrays;

class PoseCheck {
  static void check(boolean ok) {
    if (!ok) throw new AssertionError();
  }

  public static void main(String[] args) {
    float[][] p = new float[17][3];
    check(Pose.zone(p) == 0);
    p[0] = new float[] {.32f, .5f, .8f};
    p[1] = new float[] {.31f, .51f, .7f};
    p[5] = new float[] {.43f, .62f, .9f};
    p[6] = new float[] {.43f, .38f, .9f};
    p[11] = new float[] {.75f, .6f, .7f};
    p[12] = new float[] {.75f, .4f, .8f};
    check(Pose.zone(p) == 1);
    for (float[] j : p) j[0] += .18f;
    check(Pose.zone(p) == 2);
    p[1][2] = .1f;
    check(Pose.zone(p) == 0);
    p[1][2] = .8f;
    for (float[] j : p) j[1] += .24f;
    check(Pose.zone(p) == 0);
    byte[] nv = new byte[8 * 4 * 3 / 2];
    Arrays.fill(nv, (byte) 128);
    nv[2] = 16;
    nv[5] = 66;
    nv[26] = (byte) 170;
    nv[29] = (byte) 220;
    ByteBuffer b = ByteBuffer.allocate(192 * 192 * 3);
    int i = 0;
    for (int rotation : new int[] {0, 90, 180, 270}) {
      Pose.input(nv, 8, 4, rotation, b);
      check((b.get(0) & 255) == new int[] {0, 179, 237, 58}[i++]);
    }
    for (String base : new String[] {"10.0.0.1", "172.31.254.254", "192.168.255.255"}) {
      try {
        String c = Room.code(java.net.InetAddress.getByName(base).getAddress(), false, true);
        check(Room.ai(c) && base.equals(Room.address(c)));
      } catch (Exception e) {
        throw new AssertionError(e);
      }
    }
    check(Room.address("67891328") == null);
    System.out.println("AI hit zones, NV21 rotations and AI room codes passed");
  }
}
