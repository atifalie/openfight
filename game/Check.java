package pk.pulsetag.ar;

class Check {
  public static void main(String[] a) {
    Battle damage = new Battle(0, 0, false, 1);
    Battle.Bot test = damage.bots[0];
    test.hp = test.max = 4;
    test.x = test.y = .5f;
    test.r = .1f;
    if (damage.fire(.5f, .5f, .5f) != 0 || damage.dealt != 3 || damage.remaining != 1)
      throw new AssertionError("damage");
    damage.ready = 0;
    if (damage.fire(.5f, .5f, .5f) != 100 || damage.dealt != 1 || damage.remaining != 0)
      throw new AssertionError("overkill");
    int runs = 0;
    for (int l = 0; l < 5; l++)
      for (int g = 0; g < Battle.guns.length; g++)
        for (int seed = 0; seed < 20; seed++) {
          Battle b = new Battle(l, g, false, seed);
          for (int t = 0; t < 12000 && !b.win && !b.lost; t++) {
            b.tick(.016f);
            if (t % 800 == 0) b.shock();
            for (Battle.Bot bot : b.bots)
              if (bot.alive()) {
                b.fire(bot.x, bot.y, 2);
                break;
              }
            if (b.ammo < 0 || b.ammo > Battle.mag[g]) throw new AssertionError();
          }
          if (!b.win || b.cleared != 3 || b.kills < 10 + 2 * l)
            throw new AssertionError("stage " + l + " weapon " + g + " kills " + b.kills);
          runs++;
        }
    Battle b = new Battle(1, 0, true, 1);
    for (int i = 0; i < 6000; i++) b.tick(.016f);
    if (!b.lost || b.health != 0) throw new AssertionError();
    System.out.println(runs + " campaign runs won; idle damage and defeat passed");
  }
}
