package pk.pulsetag.ar;

import java.util.function.BooleanSupplier;

final class SquadCheck implements Squad.Listener {
  volatile Squad.State state;
  volatile String error;
  Squad link;

  public void update(Squad.State s) {
    state = s;
  }

  public void error(String msg) {
    error = msg;
  }

  static void waitFor(BooleanSupplier test) throws Exception {
    for (int i = 0; i < 500; i++) {
      if (test.getAsBoolean()) return;
      Thread.sleep(10);
    }
    throw new AssertionError("Timed out");
  }

  static SquadCheck open(int k, int t, String n) {
    SquadCheck x = new SquadCheck();
    x.link = new Squad(k, t, n, x);
    x.link.open(k < 0 ? "127.0.0.1" : null);
    return x;
  }

  static void run(int k, int t, int n) throws Exception {
    SquadCheck[] a = new SquadCheck[n];
    try {
      SquadCheck h = a[0] = open(k, t, "Host");
      waitFor(() -> h.state != null);
      h.link.start();
      for (int i = 1; i < n; i++) {
        final int id = i;
        a[i] = open(-1, 0, "P" + i);
        waitFor(() -> a[id].state != null && a[id].state.self == id);
      }
      waitFor(() -> h.state.count() == n);
      if (h.state.phase != Squad.WAIT) throw new AssertionError();
      h.link.start();
      for (SquadCheck p : a) {
        waitFor(() -> p.state.phase == Squad.WARM);
        p.link.send(Squad.READY);
        if (p.state.teamAI()) {
          byte[] sample = new byte[TeamLook.LENGTH];
          sample[0] = (byte) (p.state.partner() + 1);
          p.link.scan(sample);
        }
      }
      for (SquadCheck p : a) waitFor(() -> p.state.phase == Squad.LIVE);
      SquadCheck extra = open(-1, 0, "Late");
      try {
        waitFor(() -> extra.error != null);
      } finally {
        extra.link.close();
      }
      if (h.state.teamAI()) {
        for (SquadCheck p : a)
          for (int j = 0; j < n; j++)
            if (p.state.looks[j][0] != j + 1) throw new AssertionError("wrong slot");
        h.link.send(8);
        h.link.send(9);
        h.link.send(32);
        h.link.send(36);
        h.link.send(37);
        Thread.sleep(100);
        if (h.state.lead() != 0) throw new AssertionError("friendly or anonymous tag");
      }
      if (t == Squad.BADGE) {
        h.link.send(0);
        if (k != 0) h.link.send(2);
        Thread.sleep(90);
        if (h.state.lead() != 0) throw new AssertionError("Friendly tag");
      }
      int goal = h.state.goal();
      for (int i = 0; i < goal; ) {
        int shooter = k == 0 ? 1 : (i % k) * 2;
        int tag = t == Squad.BADGE ? (k == 0 ? 0 : 1) : t == Squad.AI ? 9 : 8;
        if (h.state.teamAI()) tag = i < 2 ? 34 : 35;
        a[shooter].link.send(tag);
        if (i == 0) a[shooter].link.send(tag); // duplicate within the cooldown
        i += tag == 35 || tag == 9 ? 2 : 1;
        final int score = i;
        waitFor(() -> h.state.score(shooter) == score);
        if (i < goal && (k == 0 || i % k == 0)) Thread.sleep(325);
      }
      for (SquadCheck p : a) {
        waitFor(() -> p.state.phase == Squad.DONE);
        if (p.state.score(k == 0 ? 1 : 0) != goal || p.error != null) throw new AssertionError();
      }
      System.out.println(h.state.title() + " " + h.state.rule() + " passed on " + n + " sockets");
    } finally {
      for (SquadCheck p : a) if (p != null) p.link.close();
      Thread.sleep(120);
    }
  }

  public static void main(String[] args) throws Exception {
    run(2, 2, 4);
    run(4, 2, 8);
    run(2, 0, 4);
    run(2, 1, 4);
    run(4, 0, 8);
    run(4, 1, 8);
    run(0, 2, 8);
    run(0, 2, 2);
    run(0, 0, 3);
    SquadCheck h = open(2, 1, "Host");
    waitFor(() -> h.state != null);
    SquadCheck g = open(-1, 0, "Guest");
    waitFor(() -> h.state.count() == 2);
    g.link.close();
    waitFor(() -> h.state.count() == 1);
    h.link.close();
    System.out.println("Guest departure passed");
    Thread.sleep(150);
    SquadCheck host = open(0, 0, "Host");
    waitFor(() -> host.state != null);
    SquadCheck guest = open(-1, 0, "Guest");
    waitFor(() -> host.state.count() == 2);
    host.link.start();
    waitFor(() -> guest.state.phase == Squad.WARM);
    host.link.send(Squad.READY);
    guest.link.send(Squad.READY);
    waitFor(() -> guest.state.phase == Squad.LIVE);
    guest.link.close();
    waitFor(() -> host.error != null);
    host.link.close();
    System.out.println("Live disconnect cancellation passed");
  }
}
