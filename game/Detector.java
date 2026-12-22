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

  void submit(byte[] nv, int w, int h, int rotation, long t, boolean reduced) {
    if (busy || failed || t < next) return;
    busy = true;
    next = t + (reduced ? 125 : 70);
    Pose.input(nv, w, h, rotation, pixels);
    worker.execute(
        () -> {
          try {
            model.run(pixels, points);
            result = (t << 2) | Pose.zone(points[0][0]);
          } catch (RuntimeException | LinkageError err) {
            failed = true;
            result = 0;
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
