package pk.pulsetag.ar;

import java.net.InetAddress;

public class RoomCheck {
  public static void main(String[] args) throws Exception {
    for (String base : new String[] {"10.0", "10.255", "172.16", "172.31", "192.168"})
      for (int i = 0; i < 65536; i += 37)
        for (boolean shirt : new boolean[] {false, true}) {
          String ip = base + "." + (i / 256) + "." + (i % 256);
          String c = Room.code(InetAddress.getByName(ip).getAddress(), shirt);
          if (!ip.equals(Room.address(c)) || shirt != (Integer.parseInt(c) % 2 == 1))
            throw new AssertionError(ip);
        }
    for (String s : new String[] {"", "00000000", "99999999", "1234", "10000xxx", "45782656"})
      if (Room.address(s) != null) throw new AssertionError(s);
    System.out.println("Private Wi-Fi room codes and target modes passed");
  }
}
