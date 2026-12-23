package pk.pulsetag.ar;

import java.util.Locale;

final class Room {
  // Pack all three private IPv4 blocks and the target mode into eight digits.
  static String code(byte[] b, boolean shirt) {
    if (b.length != 4) return "";
    int a = b[0] & 255, c = b[1] & 255, x = (b[2] & 255) * 256 + (b[3] & 255);
    if (a == 10) x += c * 65536;
    else if (a == 172 && c >= 16 && c <= 31) x += (256 + c - 16) * 65536;
    else if (a == 192 && c == 168) x += 272 * 65536;
    else return "";
    return String.format(Locale.US, "%08d", 10000000 + x * 2 + (shirt ? 1 : 0));
  }

  static String code(byte[] b, boolean shirt, boolean ai) {
    String classic = code(b, shirt);
    if (!ai || classic.isEmpty()) return classic;
    return Integer.toString(50000000 + (Integer.parseInt(classic) - 10000000) / 2);
  }

  static boolean ai(String code) {
    return code.matches("[0-9]{8}")
        && Integer.parseInt(code) >= 50000000
        && Integer.parseInt(code) < 50000000 + 273 * 65536;
  }

  static String address(String code) {
    if (!code.matches("[0-9]{8}")) return null;
    int n = ai(code) ? (Integer.parseInt(code) - 50000000) * 2 : Integer.parseInt(code) - 10000000;
    if (n < 0 || n >= 273 * 131072) return null;
    int x = n / 2, h = x >> 16;
    return (h < 256 ? "10." + h : h < 272 ? "172." + (h - 240) : "192.168")
        + "."
        + ((x >> 8) & 255)
        + "."
        + (x & 255);
  }

  static int rank(String n) {
    if (n.startsWith("wlan") || n.startsWith("wlp") || n.startsWith("wifi")) return 3;
    if (n.startsWith("ap") || n.startsWith("softap") || n.startsWith("swlan")) return 2;
    if (n.startsWith("eth") || n.startsWith("en")) return 1;
    return 0;
  }

  static boolean sameSubnet(byte[] a, byte[] b, int prefix) {
    if (a.length != 4 || b.length != 4 || prefix <= 0 || prefix > 32) return false;
    for (int i = 0; i < prefix; i++)
      if (((a[i / 8] ^ b[i / 8]) & (128 >> (i % 8))) != 0) return false;
    return true;
  }

  static String clean(String value) {
    StringBuilder s = new StringBuilder();
    for (char c : value.toCharArray()) {
      int n = Character.digit(c, 10);
      if (n >= 0) s.append(n);
      else if (c == '.') s.append(c);
      else if (!Character.isWhitespace(c) && c != '-' && !Character.isSpaceChar(c)) return "";
    }
    return s.toString();
  }

  static byte[] ipv4(String value) {
    String[] parts = value.split("[.]", -1);
    if (parts.length != 4) return null;
    byte[] ip = new byte[4];
    for (int i = 0; i < 4; i++) {
      if (!parts[i].matches("[0-9]{1,3}")) return null;
      int n = Integer.parseInt(parts[i]);
      if (n > 255) return null;
      ip[i] = (byte) n;
    }
    return code(ip, false).isEmpty() ? null : ip;
  }

  static String groupCode(byte[] ip) {
    String code = code(ip, false, true);
    return code.isEmpty() ? "" : Integer.toString(Integer.parseInt(code) + 20000000);
  }

  static String groupAddress(String code) {
    if (!code.matches("[0-9]{8}")) return null;
    String base = Integer.toString(Integer.parseInt(code) - 20000000);
    return ai(base) ? address(base) : null;
  }

  static String error(Exception ex) {
    if (ex instanceof java.net.BindException)
      return "Room port busy. Close the previous room and retry.";
    if (ex instanceof SecurityException)
      return "Local connection blocked. Check network permissions.";
    if (ex instanceof java.net.SocketTimeoutException)
      return "Host timed out. Check the code and Wi-Fi client isolation.";
    if (ex instanceof java.net.ConnectException)
      return "Host not accepting connections. Check the room and Wi-Fi address.";
    if (ex instanceof java.net.NoRouteToHostException)
      return "No Wi-Fi route to host. Check Wi-Fi and VPN settings.";
    if (ex instanceof java.net.ProtocolException)
      return "Target modes differ. Use the host’s current room code.";
    return "Connection lost. Check both phones are on the same Wi-Fi.";
  }
}
