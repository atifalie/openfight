package pk.pulsetag.ar;

import java.util.Random;

final class Practice {
  static final String[] names = {"PRECISION", "TRACKING", "60s CHALLENGE"};
  final int drill, count;
  final float[] x = {.287f, .50f, .713f}, y = {.435f, .50f, .375f}, radius = {.092f, .074f, .057f};
  final float[] lit = new float[3];
  final Random random;
  float seconds, until;
  int hits, bulls, shots, score, streak, best;
  boolean expired;

  Practice(int type, long seed) {
    drill = type;
    random = new Random(seed);
    count = type == 0 ? 3 : 1;
    if (type == 1) {
      radius[0] = .074f;
      move();
    }
    if (type == 2) {
      radius[0] = .076f;
      next();
    }
  }

  void move() {
    x[0] = .5f + .21f * (float) Math.sin(seconds * 1.85);
    y[0] = .455f + .11f * (float) Math.sin(seconds * 2.6);
  }

  void next() {
    float old = x[0];
    for (int i = 0; i < 10; i++) {
      x[0] = .26f + .48f * random.nextFloat();
      if (Math.abs(x[0] - old) > .12f) break;
    }
    y[0] = .30f + .28f * random.nextFloat();
    until = seconds + Math.max(.85f, 2.15f - seconds * .019f);
    lit[0] = 0;
  }

  void tick(float dt, Battle gun) {
    seconds += dt;
    gun.ready -= dt;
    if (gun.reload > 0) {
      gun.reload -= dt;
      if (gun.reload <= 0) {
        gun.reload = 0;
        gun.ammo = Battle.mag[gun.gun];
      }
    }
    for (int i = 0; i < count; i++) lit[i] = Math.max(0, lit[i] - dt);
    if (drill == 1) move();
    if (drill == 2) {
      expired = seconds >= 60;
      if (!expired && seconds >= until) {
        streak = 0;
        next();
      }
    }
  }

  int accuracy() {
    return shots == 0 ? 0 : 100 * hits / shots;
  }

  int shoot(Battle gun, float u, float v, float aspect) {
    if (expired || gun.fire(u, v, aspect) == -2) return -2;
    shots++;
    for (int i = 0; i < count; i++) {
      double d = Math.hypot((u - x[i]) / aspect, v - y[i]) / radius[i];
      if (d > 1) continue;
      int pts = d <= .27 ? 10 : d <= .60 ? 5 : 2;
      if (pts == 10) bulls++;
      score += pts;
      hits++;
      best = Math.max(best, ++streak);
      lit[i] = .13f;
      if (drill == 2) next();
      return pts;
    }
    streak = 0;
    return 0;
  }
}
