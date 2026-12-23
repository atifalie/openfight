package pk.pulsetag.ar;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

// One authoritative host. All socket writes and state changes run on the room queue.
final class Squad {
  static final int PORT = 37830, MAGIC = 0x4f463131, WAIT = 0, WARM = 1, LIVE = 2, DONE = 3;
  static final int BADGE = 0, COLOR = 1, AI = 2, READY = 20, PING = 21, SCAN = 22;

  static final class State {
    int kind, target, phase, self;
    final byte[][] looks = new byte[8][];

    boolean teamAI() {
      return target == AI && kind != 0;
    }

    int partner() {
      return self ^ 1;
    }

    int readyCount() {
      int n = 0;
      for (boolean b : ready) if (b) n++;
      return n;
    }

    final String[] names = new String[8];
    final int[] points = new int[8];
    final boolean[] ready = new boolean[8];

    State(int k, int t) {
      kind = k;
      target = t;
    }

    int capacity() {
      return kind == 2 ? 4 : 8;
    }

    int goal() {
      return kind == 0 ? 10 : kind * 10;
    }

    String title() {
      return kind == 0 ? "FREE FOR ALL" : kind + "v" + kind;
    }

    String rule() {
      return target == AI ? "AI PLAYER" : target == COLOR ? "SHIRT COLOR" : "BADGES";
    }

    String team(int i) {
      return kind == 0 ? "" : i % 2 == 0 ? "RED" : "BLUE";
    }

    String slot(int i) {
      return (target == BADGE || teamAI() ? "#" + (i + 1) + " " : "") + team(i);
    }

    int count() {
      int n = 0;
      for (String name : names) if (name != null) n++;
      return n;
    }

    boolean full() {
      return kind == 0 ? count() >= 2 : count() == capacity();
    }

    boolean enemy(int a, int b) {
      return b >= 0
          && b < capacity()
          && names[b] != null
          && a != b
          && (kind == 0 || a % 2 != b % 2);
    }

    int score(int i) {
      if (kind == 0) return points[i];
      int sum = 0;
      for (int j = i % 2; j < 8; j += 2) sum += points[j];
      return sum;
    }

    int lead() {
      int top = 0;
      for (int p : points) top = Math.max(top, p);
      return top;
    }

    String scoreLine() {
      return kind == 0
          ? "YOU " + points[self] + "    LEAD " + lead()
          : "RED " + score(0) + "    " + score(1) + " BLUE";
    }

    String roster() {
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < 8; i++)
        if (names[i] != null)
          b.append(i == self ? "› " : "  ")
              .append(slot(i))
              .append("  ")
              .append(names[i])
              .append(i == self ? "  (you)" : "")
              .append(
                  phase == WAIT
                      ? ""
                      : phase == WARM ? (ready[i] ? "  ✓" : "  …") : "   •   " + points[i])
              .append("\n");
      return b.toString().trim();
    }

    void write(DataOutputStream d, int id) throws IOException {
      d.writeByte(kind);
      d.writeByte(target);
      d.writeByte(phase);
      d.writeByte(id);
      for (int i = 0; i < 8; i++) {
        d.writeUTF(names[i] == null ? "" : names[i]);
        d.writeByte(points[i]);
        d.writeBoolean(ready[i]);
        if (teamAI()) {
          d.writeBoolean(looks[i] != null);
          if (looks[i] != null) d.write(looks[i]);
        }
      }
    }

    static State read(DataInputStream d) throws IOException {
      State s = new State(d.readUnsignedByte(), d.readUnsignedByte());
      s.phase = d.readUnsignedByte();
      s.self = d.readUnsignedByte();
      if ((s.kind != 0 && s.kind != 2 && s.kind != 4)
          || s.target > 2
          || s.phase > DONE
          || s.self >= s.capacity()) throw new IOException();
      for (int i = 0; i < 8; i++) {
        String n = d.readUTF();
        if (!n.isEmpty()) s.names[i] = clean(n);
        s.points[i] = d.readUnsignedByte();
        s.ready[i] = d.readBoolean();
        if (s.teamAI() && d.readBoolean()) {
          s.looks[i] = new byte[TeamLook.LENGTH];
          d.readFully(s.looks[i]);
        }
      }
      return s;
    }

    State copy() {
      State r = new State(kind, target);
      r.phase = phase;
      r.self = self;
      System.arraycopy(looks, 0, r.looks, 0, 8);
      System.arraycopy(names, 0, r.names, 0, 8);
      System.arraycopy(points, 0, r.points, 0, 8);
      System.arraycopy(ready, 0, r.ready, 0, 8);
      return r;
    }
  }

  interface Listener {
    void update(State s);

    void error(String message);
  }

  final Listener listener;
  private final ScheduledExecutorService queue = Executors.newSingleThreadScheduledExecutor();
  private final Set<Socket> sockets = ConcurrentHashMap.newKeySet();
  private final Socket[] peers = new Socket[8];
  private final long[] last = new long[8];
  private volatile ServerSocket server;
  private volatile boolean closed;
  private final boolean host;
  private State s;
  private Socket upstream;
  private long warm;

  Squad(int kind, int target, String name, Listener l) {
    listener = l;
    host = kind >= 0;
    s = new State(kind, target);
    s.names[0] = clean(name);
  }

  static String clean(String n) {
    String v = n.replaceAll("[\\p{Cntrl}\\p{Cf}]", "").trim();
    return v.isEmpty() ? "Player" : v.substring(0, Math.min(16, v.length()));
  }

  private void post(Runnable r) {
    try {
      queue.execute(
          () -> {
            if (!closed) r.run();
          });
    } catch (RejectedExecutionException ignored) {
    }
  }

  private static void drop(Closeable c) {
    try {
      if (c != null) c.close();
    } catch (IOException ignored) {
    }
  }

  private void forget(Socket x) {
    sockets.remove(x);
    drop(x);
  }

  interface Route {
    void bind(Socket socket, InetAddress address) throws IOException;
  }

  void open(String ip) {
    open(ip, (socket, address) -> {});
  }

  void open(String ip, Route route) {
    queue.scheduleAtFixedRate(
        () -> {
          if (closed) return;
          if (host) {
            if (s.phase == WARM
                && System.nanoTime() - warm > (s.teamAI() ? 180000000000L : 20000000000L)) {
              error("Camera timeout. Start a new room.");
              return;
            }
            for (int i = 1; i < 8; i++) if (peers[i] != null) write(peers[i], PING);
          } else if (upstream != null) write(upstream, PING);
        },
        2,
        2,
        TimeUnit.SECONDS);
    new Thread(
            () -> {
              try {
                if (host) {
                  ServerSocket ss = new ServerSocket();
                  server = ss;
                  if (closed) {
                    drop(ss);
                    return;
                  }
                  ss.setReuseAddress(true);
                  ss.bind(new InetSocketAddress(PORT));
                  post(this::publish);
                  while (!closed) {
                    Socket x = ss.accept();
                    if (closed || sockets.size() >= 12) {
                      drop(x);
                      continue;
                    }
                    sockets.add(x);
                    if (closed) {
                      forget(x);
                      break;
                    }
                    new Thread(() -> receive(x), "Squad peer").start();
                  }
                } else {
                  Socket x = new Socket();
                  sockets.add(x);
                  if (closed) {
                    forget(x);
                    return;
                  }
                  InetAddress peer = InetAddress.getByName(ip);
                  route.bind(x, peer);
                  x.connect(new InetSocketAddress(peer, PORT), 6500);
                  receive(x);
                }
              } catch (IOException | SecurityException ex) {
                post(() -> error(Room.error(ex)));
              }
            },
            "Squad link")
        .start();
  }

  private void receive(Socket x) {
    try {
      x.setTcpNoDelay(true);
      x.setSoTimeout(9000);
      DataInputStream d = new DataInputStream(new BufferedInputStream(x.getInputStream()));
      if (host) {
        if (d.readInt() != MAGIC) {
          reject(x, "Different game versions. Update both phones.");
          return;
        }
        String name = clean(d.readUTF());
        post(() -> join(x, name));
      } else {
        DataOutputStream o = new DataOutputStream(x.getOutputStream());
        o.writeInt(MAGIC);
        o.writeUTF(s.names[0]);
        o.flush();
        post(() -> upstream = x);
      }
      while (!closed) {
        int v = d.readUnsignedByte();
        if (v == PING) continue;
        if (host) {
          byte[] look = v == SCAN ? new byte[TeamLook.LENGTH] : null;
          if (look != null) d.readFully(look);
          post(
              () -> {
                for (int i = 1; i < 8; i++)
                  if (peers[i] == x) {
                    if (look != null) register(i, look);
                    else command(i, v);
                  }
              });
        } else if (v == 1) {
          State snap = State.read(d);
          post(
              () -> {
                s = snap;
                listener.update(snap);
              });
          if (snap.phase == DONE) return;
        } else if (v == 2) {
          String reason = d.readUTF();
          post(() -> error(reason));
          return;
        } else throw new IOException();
      }
    } catch (IOException e) {
      post(
          () -> {
            if (!host) {
              if (s.phase != DONE)
                error(
                    s.kind < 0
                        ? "Room handshake failed. Check both phones use the same build."
                        : "Host disconnected. Rejoin a new room.");
              return;
            }
            for (int i = 1; i < 8; i++)
              if (peers[i] == x) {
                peers[i] = null;
                if (s.phase == WAIT) {
                  s.names[i] = null;
                  publish();
                } else if (s.phase != DONE) error("A player disconnected. Round cancelled.");
              }
          });
    } finally {
      forget(x);
    }
  }

  private void join(Socket x, String name) {
    if (x.isClosed()) return;
    if (s.phase == WAIT)
      for (int i = 1; i < s.capacity(); i++)
        if (peers[i] == null) {
          peers[i] = x;
          s.names[i] = name;
          publish();
          return;
        }
    reject(x, "Room is full or already playing.");
  }

  private void reject(Socket x, String msg) {
    try {
      DataOutputStream d = new DataOutputStream(x.getOutputStream());
      d.writeByte(2);
      d.writeUTF(msg);
      d.flush();
    } catch (IOException ignored) {
    }
    forget(x);
  }

  private void write(Socket x, int v) {
    try {
      x.getOutputStream().write(v);
    } catch (IOException ex) {
      drop(x);
    }
  }

  private void publish() {
    for (int i = 1; i < 8; i++)
      if (peers[i] != null)
        try {
          DataOutputStream o =
              new DataOutputStream(new BufferedOutputStream(peers[i].getOutputStream()));
          o.writeByte(1);
          s.write(o, i);
          o.flush();
        } catch (IOException e) {
          drop(peers[i]);
        }
    listener.update(s.copy());
  }

  void start() {
    post(
        () -> {
          if (host && s.phase == WAIT && s.full()) {
            s.phase = WARM;
            warm = System.nanoTime();
            publish();
          }
        });
  }

  void send(int v) {
    post(
        () -> {
          if (host) command(0, v);
          else if (upstream != null) write(upstream, v);
        });
  }

  void scan(byte[] look) {
    if (look == null || look.length != TeamLook.LENGTH) return;
    post(
        () -> {
          if (host) register(0, look);
          else if (upstream != null)
            try {
              DataOutputStream d = new DataOutputStream(upstream.getOutputStream());
              d.writeByte(SCAN);
              d.write(look);
              d.flush();
            } catch (IOException e) {
              drop(upstream);
            }
        });
  }

  private void register(int id, byte[] look) {
    if (!s.teamAI() || s.phase != WARM || s.ready[id]) return;
    s.looks[id ^ 1] = look.clone();
    command(id, READY);
  }

  private void command(int id, int v) {
    if (s.phase == WARM && v == READY && !s.ready[id]) {
      if (s.teamAI() && s.looks[id ^ 1] == null) return;
      s.ready[id] = true;
      boolean all = true;
      for (int i = 0; i < 8; i++) if (s.names[i] != null && !s.ready[i]) all = false;
      if (all) s.phase = LIVE;
      publish();
      return;
    }
    if (s.phase != LIVE) return;
    boolean head = v == 9;
    if (s.teamAI()) {
      if (v < 32 || v >= 48 || !s.enemy(id, (v - 32) / 2)) return;
      head = (v & 1) == 1;
    } else if (s.target == BADGE ? !s.enemy(id, v) : v != 8 && (s.target != AI || v != 9)) return;
    long now = System.nanoTime();
    if (last[id] != 0 && now - last[id] < 300000000L) return;
    last[id] = now;
    s.points[id] += Math.min(s.goal() - s.score(id), head ? 2 : 1);
    if (s.score(id) >= s.goal()) s.phase = DONE;
    publish();
  }

  private void error(String msg) {
    if (host) for (Socket x : peers) if (x != null) reject(x, msg);
    listener.error(msg);
    close();
  }

  void close() {
    closed = true;
    queue.shutdownNow();
    new Thread(
            () -> {
              drop(server);
              for (Socket x : sockets) drop(x);
            },
            "Squad close")
        .start();
  }
}
