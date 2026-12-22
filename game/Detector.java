package pk.pulsetag.ar;

import android.content.res.AssetManager;
import java.io.*;
import java.nio.*;
import java.util.concurrent.*;
import org.tensorflow.lite.Interpreter;

// Preview thread owns submit/close. Only the worker touches the interpreter.
final class Detector {
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final ByteBuffer pixels =
      ByteBuffer.allocateDirect(192 * 192 * 3).order(ByteOrder.nativeOrder());
  private final float[][][][] points = new float[1][1][17][3];
  private Interpreter model;
  private volatile boolean busy = true;
  volatile boolean failed;
  private long next;
  private volatile long result;

  private final TeamLook.Scan scan = new TeamLook.Scan();
  private volatile long scanUntil;
  private volatile byte[] captured;
  private volatile long teamResult;
  private int previous = -1;

  void scan(long now) {
    if (now > scanUntil && captured == null) scanUntil = now + 5000;
  }

  byte[] captured() {
    return captured;
  }

  String progress(long now) {
    return captured != null
        ? "Scan complete"
        : now <= scanUntil ? "Hold steady   " + scan.count + " / 6" : "Center chest, tap SCAN";
  }

  int target(long now) {
    long r = teamResult;
    return now - (r >>> 8) < 210 ? (int) (r & 255) : 0;
  }

  void classify(Squad.State g, int z, long time) {
    byte[] look = z == 0 ? null : TeamLook.sample(pixels, points[0][0]);
    if (g.phase == Squad.WARM) {
      if (captured == null && time <= scanUntil) captured = scan.add(z == Pose.BODY ? look : null);
      else if (captured == null) scan.add(null);
      return;
    }
    int id = TeamLook.match(look, g);
    int value =
        id < 0
            ? 0
            : !g.enemy(g.self, id)
                ? 1
                : previous >= 0 && g.enemy(g.self, previous) ? 32 + 2 * id + z - 1 : 0;
    previous = id;
    teamResult = (time << 8) | value;
  }

  Detector(AssetManager assets) {
    worker.execute(
        () -> {
          try (InputStream in = assets.open("pose.tflite")) {
            ByteBuffer weights = ByteBuffer.allocateDirect(4758512).order(ByteOrder.nativeOrder());
            byte[] part = new byte[32768];
            int n;
            while ((n = in.read(part)) != -1) weights.put(part, 0, n);
            ((java.nio.Buffer) weights).flip();
            model = new Interpreter(weights, new Interpreter.Options().setNumThreads(2));
            busy = false;
          } catch (IOException | RuntimeException | LinkageError err) {
            failed = true;
          }
        });
  }

  void submit(byte[] nv, int w, int h, int rotation, long t, boolean reduced, Squad.State group) {
    if (busy || failed || t < next) return;
    busy = true;
    next = t + (reduced ? 125 : 70);
    Pose.input(nv, w, h, rotation, pixels);
    worker.execute(
        () -> {
          try {
            model.run(pixels, points);
            int z = Pose.zone(points[0][0]);
            if (group != null && group.teamAI()) classify(group, z, t);
            result = (t << 2) | z;
          } catch (RuntimeException | LinkageError err) {
            failed = true;
            result = 0;
            teamResult = 0;
          } finally {
            busy = false;
          }
        });
  }

  boolean started() {
    return result != 0;
  }

  int zone(long now) {
    long snapshot = result;
    return now - (snapshot >>> 2) < 210 ? (int) (snapshot & 3) : 0;
  }

  String hint() {
    return failed ? "AI unavailable" : result == 0 ? "Loading AI…" : "Center one player";
  }

  void close() {
    worker.execute(
        () -> {
          if (model != null) model.close();
        });
    worker.shutdown();
  }
}
