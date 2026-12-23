package pk.pulsetag.ar;

import java.util.Random;

final class Battle {
  static final String[] sectors = {
    "Dust Point", "Iron Pass", "West Ridge", "Red Station", "Last Signal"
  };
  static final String[] guns = {"Kestrel", "Wasp", "Hammer", "Lynx", "Viper"};
  static final int[] mag = {18, 36, 6, 15, 8},
      delay = {172, 85, 500, 225, 395},
      damage = {3, 2, 10, 4, 8},
      load = {1610, 1460, 1840, 1180, 1420};

  static class Bot {
    int kind, hp, max;
    float base, x, y, depth, phase, r, age, period, flash, warning;

    boolean alive() {
      return hp > 0;
    }
  }

  final Bot[] bots = new Bot[6];
  final Random rng;
  int power, shield;
  int dealt, remaining;
  int gun, level, wave, health, ammo, score, kills, combo, bestCombo, shots, hits, todo, cleared;
  float time, spawn, ready, reload, emp, pain, stun, chain, banner, slow;
  boolean win, lost, endless;

  Battle(int stage, int weapon, boolean infinite, long seed) {
    rng = new Random(seed);
    gun = weapon;
    level = stage;
    endless = infinite;
    for (int i = 0; i < bots.length; i++) bots[i] = new Bot();
    health = 100;
    ammo = mag[gun];
    next();
  }

  void next() {
    wave++;
    todo = wave % 3 == 0 ? 1 : 3 + wave % 3 + level;
    spawn = 1.6f;
    banner = 1.5f;
    health = Math.min(100 + shield * 10, health + 18);
    ammo = mag[gun];
    reload = 0;
  }

  void create(Bot b) {
    boolean boss = wave % 3 == 0;
    b.kind = boss ? 3 : rng.nextInt(level == 0 && wave == 1 ? 1 : 3);
    b.hp = b.max = boss ? 38 + level * 14 : new int[] {5, 3, 10}[b.kind] + level;
    b.r = boss ? .155f : b.kind == 2 ? .091f : .074f;
    b.base = boss ? .5f : .22f + rng.nextFloat() * .56f;
    b.phase = rng.nextFloat() * 6.28f;
    b.depth = boss ? .33f : .235f + rng.nextFloat() * .34f;
    b.age = b.flash = b.warning = 0;
    b.period = (boss ? 2.4f : b.kind == 1 ? 3.5f : 4.8f) - level * .19f;
    todo--;
  }

  void tick(float dt) {
    if (lost || win) return;
    time += dt;
    banner -= dt;
    ready -= dt;
    emp -= dt;
    stun -= dt;
    pain -= dt;
    chain -= dt;
    if (chain <= 0) combo = 0;
    if (reload > 0) {
      reload -= dt;
      if (reload <= 0) ammo = mag[gun];
    }
    int count = 0;
    spawn -= dt;
    for (Bot b : bots) if (b.alive()) count++;
    if (todo > 0 && spawn <= 0 && count < Math.min(4, 2 + level)) {
      for (Bot b : bots)
        if (!b.alive()) {
          create(b);
          count++;
          spawn = 1.32f - .14f * level;
          break;
        }
    }
    for (Bot b : bots)
      if (b.alive()) {
        b.flash -= dt;
        if (stun <= 0) b.age += dt;
        float rate = b.kind == 1 ? 2.1f : b.kind == 3 ? .95f + level * .23f : 1.25f;
        b.x = b.base + (b.kind == 3 ? .23f : .134f) * (float) Math.sin(b.age * rate + b.phase);
        b.y = b.depth + .043f * (float) Math.sin(b.age * 1.8f + b.phase);
        b.warning = (b.age % b.period) / b.period;
        if (b.kind == 3 && level > 0) {
          b.y += .094f * (float) Math.sin(b.age * (1 + level * .42));
          if (level >= 2 && b.age > 4 && count < 2 && todo == 0 && b.age % 6 < dt && stun <= 0) {
            for (Bot escort : bots)
              if (!escort.alive()) {
                escort.kind = 1;
                escort.hp = escort.max = 4 + level;
                escort.base = .25f;
                escort.depth = .52f;
                escort.x = .25f;
                escort.y = .52f;
                escort.r = .073f;
                escort.age = escort.flash = escort.warning = 0;
                escort.period = 3;
                count++;
                break;
              }
          }
        }
        if (stun <= 0 && b.age >= b.period && b.warning < dt / b.period) {
          health = Math.max(0, health - (b.kind == 3 ? 18 : b.kind == 2 ? 14 : 9));
          pain = .32f;
          if (health == 0) {
            lost = true;
            return;
          }
        }
      }
    if (todo == 0 && count == 0) {
      cleared++;
      score += 100;
      if (wave == 3 && !endless) {
        win = true;
        score += health * 5;
        return;
      }
      if (endless && wave % 3 == 0) level = Math.min(4, level + 1);
      next();
    }
  }

  boolean shock() {
    if (emp > 0 || win || lost) return false;
    emp = 12;
    stun = 2.7f;
    return true;
  }

  void reload() {
    if (ammo < mag[gun] && reload <= 0) reload = load[gun] / 1000f;
  }

  int fire(float x, float y, float aspect) {
    if (win || lost || reload > 0 || ready > 0 || ammo <= 0) return -2;
    shots++;
    ammo--;
    ready = delay[gun] / 1000f;
    if (ammo == 0) reload();
    Bot target = null;
    float nearest = Float.MAX_VALUE;
    for (Bot b : bots)
      if (b.alive()) {
        float dx = x - b.x, dy = (y - b.y) * aspect, dist = dx * dx + dy * dy;
        float radius = b.r * (gun == 2 ? 1.37f : 1.1f);
        if (dist < radius * radius && dist < nearest) {
          nearest = dist;
          target = b;
        }
      }
    if (target == null) {
      combo = 0;
      return -1;
    }
    hits++;
    dealt = Math.min(target.hp, damage[gun] + power);
    target.hp -= dealt;
    remaining = target.hp;
    target.flash = .095f;
    if (target.hp > 0) return 0;
    kills++;
    combo++;
    bestCombo = Math.max(combo, bestCombo);
    chain = 3.2f;
    int pts = (target.kind == 3 ? 500 : 100) * Math.min(5, combo);
    score += pts;
    return pts;
  }
}
