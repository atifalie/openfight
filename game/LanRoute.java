package pk.pulsetag.ar;

import android.content.Context;
import android.net.*;
import java.io.IOException;
import java.net.*;
import java.util.*;

final class LanRoute {
  private static boolean usable(InetAddress a) {
    return a instanceof Inet4Address && a.isSiteLocalAddress();
  }

  // Prefer the actual Wi-Fi link, even when Android uses cellular as its default.
  static List<Link> wifi(Context context) {
    List<Link> links = new ArrayList<>();
    try {
      ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
      if (cm == null) return links;
      for (Network n : cm.getAllNetworks()) {
        NetworkCapabilities caps = cm.getNetworkCapabilities(n);
        if (caps == null
            || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue;
        LinkProperties props = cm.getLinkProperties(n);
        if (props != null)
          for (LinkAddress a : props.getLinkAddresses())
            if (usable(a.getAddress())) links.add(new Link(n, a.getAddress(), a.getPrefixLength()));
      }
    } catch (RuntimeException ignored) {
    }
    return links;
  }

  static final class Link {
    final Network network;
    final InetAddress ip;
    final int prefix;

    Link(Network n, InetAddress a, int bits) {
      network = n;
      ip = a;
      prefix = bits;
    }
  }

  static String address(Context context) {
    List<Link> links = wifi(context);
    if (!links.isEmpty()) return links.get(0).ip.getHostAddress();
    int best = 0;
    String result = "";
    try {
      for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
        String name = ni.getName().toLowerCase(Locale.ROOT);
        int rank = Room.rank(name);
        if (rank <= best) continue;
        for (InetAddress ip : Collections.list(ni.getInetAddresses()))
          if (usable(ip)) {
            result = ip.getHostAddress();
            best = rank;
            break;
          }
      }
    } catch (Exception ignored) {
    }
    return result;
  }

  static void route(Context context, Socket socket, InetAddress peer) throws IOException {
    for (Link link : wifi(context))
      if (Room.sameSubnet(link.ip.getAddress(), peer.getAddress(), link.prefix)) {
        link.network.bindSocket(socket);
        return;
      }
  }
}
