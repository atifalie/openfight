package pk.pulsetag.ar;

class PracticeCheck {
  static void check(boolean v) {
    if (!v) throw new AssertionError();
  }

  public static void main(String[] args) {
    for (int gun = 0; gun < Battle.guns.length; gun++) {
      Battle b = new Battle(0, gun, false, 1);
      Practice p = new Practice(0, 1);
      check(p.shoot(b, .5f, .5f, .5f) == 10);
      check(p.shoot(b, .5f, .5f, .5f) == -2);
      for (int i = 1; i < Battle.mag[gun]; i++) {
        p.tick(.51f, b);
        check(p.shoot(b, p.x[0], p.y[0], .5f) == 10);
      }
      check(b.ammo == 0 && b.reload > 0);
      p.tick(2, b);
      check(b.ammo == Battle.mag[gun]);
      check(p.shoot(b, .1f, .1f, .5f) == 0 && p.streak == 0 && p.accuracy() < 100);
      p.tick(1, b);
      check(p.shoot(b, .5f + .074f * .5f * .5f, .50f, .5f) == 5);
      p.tick(1, b);
      check(p.shoot(b, .50f, .56f, .5f) == 2);
      p = new Practice(1, 3);
      p.tick(1, b);
      check(p.x[0] > .6f);
      p = new Practice(2, 4);
      float u = p.x[0];
      check(p.shoot(b, u, p.y[0], .5f) == 10 && p.x[0] != u);
      p.tick(59, b);
      check(!p.expired);
      p.tick(1, b);
      check(p.expired && p.shoot(b, p.x[0], p.y[0], .5f) == -2);
    }
    System.out.println(
        "Practice scoring, cooldown, reload, motion and timer passed on all weapons");
  }
}
