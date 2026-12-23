package pk.pulsetag.ar;

import java.net.InetAddress;

public class RoomCheck {
  public static void main(String[] args) throws Exception {
    for (String base : new String[] {"10.0", "10.255", "172.16", "172.31", "192.168"})
      for (int i = 0; i < 65536; i += 37)
        for (boolean shirt : new boolean[] {false, true}) {
          String ip = base + "." + (i / 256) + "." + (i % 256);
          byte[] raw = InetAddress.getByName(ip).getAddress();
          String c = Room.code(raw, shirt);
          String group = Room.groupCode(raw);
          if (!ip.equals(Room.groupAddress(group))
              || Room.address(group) != null
              || Room.groupAddress(c) != null
              || !java.util.Arrays.equals(raw, Room.ipv4(ip))) throw new AssertionError(ip);
          if (!ip.equals(Room.address(c)) || shirt != (Integer.parseInt(c) % 2 == 1))
            throw new AssertionError(ip);
        }
    for (String s : new String[] {"", "00000000", "99999999", "1234", "10000xxx", "45782656"})
      if (Room.address(s) != null) throw new AssertionError(s);
    if (Room.rank("wlan0") <= Room.rank("tun0")
        || Room.rank("rmnet_data0") != 0
        || Room.rank("docker0") != 0
        || Room.rank("br-1") != 0) throw new AssertionError();
    if (!Room.clean("۸۷۸۹- ۱۲۳۴").equals("87891234")
        || Room.ipv4("192.168.0.999") != null
        || Room.ipv4("8.8.8.8") != null) throw new AssertionError();
    if (!Room.sameSubnet(Room.ipv4("192.168.18.23"), Room.ipv4("192.168.18.90"), 24)
        || Room.sameSubnet(Room.ipv4("192.168.18.23"), Room.ipv4("192.168.19.1"), 24))
      throw new AssertionError();
    System.out.println("Private Wi-Fi room codes and target modes passed");
  }
}
