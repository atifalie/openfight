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
}
