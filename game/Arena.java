package pk.pulsetag.ar;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.*;
import android.hardware.Camera;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class Arena extends Activity implements SensorEventListener {
  final int lime = 0xffeab853, ink = 0xff141614, ice = 0xffe1dac9;
  Handler ui = new Handler(Looper.getMainLooper());
  ExecutorService tx = Executors.newSingleThreadExecutor();
  SensorManager sensors;
  ToneGenerator tone;
  SharedPreferences prefs;
  volatile int epoch;
  volatile Socket socket;
  volatile ServerSocket server;
  volatile long seen, frame;
  volatile int fps, quality = 1, thermal, previewWidth;
  volatile boolean saver;
  float swayX, swayY;
  int displayRotation;
  PowerManager battery;

  volatile boolean reducedAI;

  int cap() {
    return Performance.cap(saver || battery.isPowerSaveMode(), thermal);
  }

  void heatCheck(int e) {
    if (e != epoch || !playing) return;
    if (Build.VERSION.SDK_INT >= 29) thermal = battery.getCurrentThermalStatus();
    int rate = cap();
    reducedAI = rate == 30;
    hud.model.setBudget(Performance.height(quality, rate == 30, thermal), rate);
    ui.postDelayed(() -> heatCheck(e), 3000);
  }

  void graphics() {
    page(false);
    label("GRAPHICS", 29, Color.WHITE);
    label(
        "Higher settings sharpen the weapon and camera. If the camera stays below 24 FPS, preview"
            + " resolution steps down automatically.",
        15,
        ice);
    for (int i = 0; i < 4; i++) {
      final int k = i;
      button(
          Performance.names[i] + "    /    " + Performance.widths[i] + " px camera target",
          quality == k ? lime : 0xe4262929,
          () -> {
            quality = k;
            prefs.edit().putInt("quality", k).apply();
            graphics();
          });
    }
    button(
        "POWER SAVER    /    " + (saver ? "ON • 30 FPS" : "OFF • UP TO 60 FPS"),
        0xe4262929,
        () -> {
          saver = !saver;
          prefs.edit().putBoolean("saver", saver).apply();
          graphics();
        });
    label(
        "Battery saver or a warm device can limit frame rate. CAM counts preview frames. 3D counts"
            + " presented weapon frames.",
        14,
        ice);
    button("BACK", lime, this::settings);
  }

  volatile boolean playing;
  HandlerThread worker;
  Handler bg;
  Camera cam;
  int mode, me, them, best, shots;
  long flash, hit, start, last, stamp;
  float dx, dy, ax, ay;
  boolean gyro;
  Hud hud;
  TextView status;
  LinearLayout menu;
  FrameLayout root;

  long now() {
    return SystemClock.elapsedRealtime();
  }

  public void onCreate(Bundle b) {
    super.onCreate(b);
    sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
    prefs = getSharedPreferences("stats", 0);
    best = prefs.getInt("best", 0);
    worker = new HandlerThread("Preview");
    worker.start();
    setup();
    bg = new Handler(worker.getLooper());
    try {
      tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 65);
    } catch (Exception ignored) {
    }
    getWindow().addFlags(128);
    getWindow().getDecorView().setSystemUiVisibility(5894);
    home("");
    if (b == null || checkSelfPermission("android.permission.CAMERA") == 0) request(3);
  }

  int dp(int n) {
    return (int) (n * getResources().getDisplayMetrics().density);
  }

  TextView label(String s, int size, int col) {
    TextView v = new TextView(this);
    v.setText(s);
    v.setTextSize(size);
    v.setTextColor(col);
    v.setTypeface(Typeface.DEFAULT_BOLD);
    v.setPadding(0, dp(6), 0, dp(6));
    menu.addView(v);
    return v;
  }

  void button(String s, int color, Runnable action) {
    TextView v = label(s, 16, color == lime ? ink : Color.WHITE);
    v.setBackgroundColor(color);
    v.setGravity(17);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(43));
    p.topMargin = dp(5);
    v.setLayoutParams(p);
    v.setOnClickListener(x -> action.run());
  }

  Bitmap droneArt, scene;
  boolean holdAim;
  int credits, power, shield;
  int stage, gun, unlocked;
  boolean infinite, ar, aim, sound, musicOn, shirt;
  Battle game;
  SoundPool pool;
  int[] sounds = new int[25];
  MediaPlayer music;

  Bitmap read(String s) {
    try (InputStream f = getAssets().open(s)) {
      return BitmapFactory.decodeStream(f);
    } catch (Exception e) {
      return null;
    }
  }

  void setup() {
    battery = (PowerManager) getSystemService(POWER_SERVICE);
    quality = prefs.getInt("quality", 1);
    saver = prefs.getBoolean("saver", false);
    credits = prefs.getInt("credits", 0);
    power = prefs.getInt("power", 0);
    shield = prefs.getInt("shield", 0);
    buttonOpacity = Math.max(10, Math.min(100, prefs.getInt("buttonOpacity", 100)));
    holdAim = prefs.getBoolean("holdAim", false);
    droneArt = read("drone.png");
    scene = read("yard.png");
    unlocked = prefs.getInt("level", 0);
    stage = unlocked;
    gun = prefs.getInt("gun", 0);
    sound = prefs.getBoolean("sound", true);
    musicOn = prefs.getBoolean("music", true);
    aim = prefs.getBoolean("cameraAim", true);
    ar = true;
    shirt = true;
    pool = new SoundPool.Builder().setMaxStreams(10).build();
    try {
      for (int i = 0; i < sounds.length; i++)
        try (android.content.res.AssetFileDescriptor f = getAssets().openFd("fx" + i + ".ogg")) {
          sounds[i] = pool.load(f, 1);
        }
      try (android.content.res.AssetFileDescriptor f = getAssets().openFd("orbit.ogg")) {
        music = new MediaPlayer();
        music.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
        music.setLooping(true);
        music.setVolume(.34f, .34f);
        music.prepare();
      }
    } catch (Exception e) {
      if (music != null) music.release();
      music = null;
    }
  }

  void fx(int n) {
    if (sound)
      pool.play(
          sounds[n],
          .77f,
          .77f,
          1,
          0,
          (n < 3 || n == 17 || n == 18) ? .965f + (float) Math.random() * .07f : 1);
  }

  boolean resumeRange, away, pendingPlay;
  int awayId;

  void startWhenVisible() {
    if (away) pendingPlay = true;
    else play();
  }

  public void onResume() {
    super.onResume();
    away = false;
    awayId++;
    if (pendingPlay) {
      pendingPlay = false;
      play();
    }
    if (resumeRange) {
      resumeRange = false;
      if (checkSelfPermission("android.permission.CAMERA") == 0) launch(3);
    }
    if (music != null && musicOn) music.start();
  }

  public void onPause() {
    away = true;
    if (music != null) music.pause();
    if (hud != null) hud.clearInput();
    if (mode == 0 && hud != null) {
      hud.pause = true;
      hud.invalidate();
    }
    super.onPause();
  }

  boolean mainMenu;

  void page(boolean hero) {
    mainMenu = hero;
    FrameLayout layer = new FrameLayout(this);
    layer.setBackgroundColor(ink);
    ImageView art = new ImageView(this);
    art.setScaleType(ImageView.ScaleType.CENTER_CROP);
    art.setImageBitmap(scene);
    art.setAlpha(hero ? .84f : .23f);
    layer.addView(art);
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    layer.addView(scroll);
    menu = new LinearLayout(this);
    menu.setOrientation(1);
    menu.setGravity(16);
    menu.setPadding(dp(24), dp(10), dp(24), dp(12));
    if (hero) {
      scroll.setBackground(
          new android.graphics.drawable.GradientDrawable(
              android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
              new int[] {0xdb081118, 0x080d1519, 0xe3081017}));
    }
    scroll.addView(menu);
    setContentView(layer);
  }

  String callsign() {
    return prefs.getString("name", "Rookie");
  }

  int xp() {
    return prefs.getInt("xp", 0);
  }

  int rank() {
    int n = 0;
    while (n + 1 < levels.length && xp() >= levels[n + 1]) n++;
    return n;
  }

  static final int[] levels = {0, 150, 500, 1200, 2500, 5000};
  static final String[] titles = {"RECRUIT", "SCOUT", "RANGER", "VETERAN", "ELITE", "LEGEND"};
  static final String[] colors = {"RED", "CYAN", "AMBER", "LIME"};
  static final int[] dots = {0xffff3618, 0xff31f6ff, 0xffffbf24, 0xffa6ff33};
  int optic;

  int award(int gained, boolean won, boolean duel, int score, String sector) {
    SharedPreferences.Editor edit = prefs.edit().putInt("xp", xp() + gained);
    if (won) {
      String key = duel ? "duelWins" : "clears";
      edit.putInt(key, prefs.getInt(key, 0) + 1);
    }
    if (!duel && score > 0) {
      int pts = score;
      String line = callsign() + "   /   " + sector;
      for (int i = 0; i < 5; i++) {
        int old = prefs.getInt("points" + i, 0);
        if (pts > old) {
          String prev = prefs.getString("entry" + i, "");
          edit.putInt("points" + i, pts).putString("entry" + i, line);
          line = prev;
          pts = old;
        }
        if (pts == 0) break;
      }
    }
    edit.apply();
    return gained;
  }

  void profile() {
    page(false);
    label("CAREER     /     " + titles[rank()], 26, lime);
    label(
        xp()
            + " XP"
            + (rank() == levels.length - 1
                ? "   •   MAX RANK"
                : "     /     " + (levels[rank() + 1] - xp()) + " XP TO " + titles[rank() + 1]),
        16,
        ice);
    EditText name = new EditText(this);
    name.setText(callsign());
    name.setSingleLine(true);
    name.setHint("Callsign");
    name.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(16)});
    menu.addView(name);
    button(
        "SAVE CALLSIGN",
        lime,
        () -> {
          String v = name.getText().toString().trim();
          if (v.isEmpty()) {
            name.setError("Enter a callsign");
            return;
          }
          prefs.edit().putString("name", v).apply();
          home("");
        });
    button("BACK TO LOBBY", 0xe4262929, () -> home(""));
    label("GROUP VICTORIES    /    " + prefs.getInt("groupWins", 0), 16, ice);
    label("ACHIEVEMENTS", 18, lime);
    int kills = prefs.getInt("total", 0), wins = prefs.getInt("duelWins", 0);
    badge("First contact", kills, 1, "drone");
    badge("Drone hunter", kills, 100, "drones");
    badge("Sector secured", prefs.getInt("clears", 0), 1, "sector");
    badge("Duel ace", wins, 5, "duel wins");
    label("SOLO   /   TOP 5 ON THIS PHONE", 18, lime);
    if (!prefs.contains("points0")) label("Finish a solo run to post a score.", 15, ice);
    for (int i = 0; i < 5 && prefs.contains("points" + i); i++)
      label(
          (i + 1)
              + "    "
              + prefs.getInt("points" + i, 0)
              + " PTS     "
              + prefs.getString("entry" + i, ""),
          16,
          Color.WHITE);
    button("BACK TO LOBBY", 0xe4262929, () -> home(""));
  }

  void badge(String title, int value, int goal, String unit) {
    label(
        (value >= goal ? "★   " : "☆   ")
            + title
            + "    "
            + Math.min(value, goal)
            + " / "
            + goal
            + " "
            + unit,
        16,
        value >= goal ? lime : ice);
  }

  TextView navText(String text, int size, int color, boolean bold) {
    TextView v = new TextView(this);
    v.setText(text);
    v.setTextColor(color);
    v.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
    v.setIncludeFontPadding(false);
    v.setSingleLine();
    v.setEllipsize(android.text.TextUtils.TruncateAt.END);
    v.setAutoSizeTextTypeUniformWithConfiguration(dp(9), dp(size), 1, 0);
    v.setGravity(Gravity.CENTER_VERTICAL);
    return v;
  }

  View symbol(int id, int color) {
    return new View(this) {
      final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);

      protected void onDraw(Canvas c) {
        c.scale(getWidth() / 24f, getHeight() / 24f);
        pen.setColor(color);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.8f);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        switch (id) {
          case 0:
            c.drawRoundRect(2, 6, 22, 20, 3, 3, pen);
            c.drawLines(new float[] {7, 6, 9, 3, 9, 3, 15, 3, 15, 3, 17, 6}, pen);
            c.drawCircle(12, 13, 4, pen);
            break;
          case 1:
            for (int i = 0; i < 2; i++) {
              c.drawCircle(6 + i * 12, 8, 3, pen);
              c.drawArc(1 + i * 12, 14, 11 + i * 12, 24, 180, 180, false, pen);
            }
            break;
          case 2:
            c.drawLines(
                new float[] {5, 22, 5, 3, 5, 4, 20, 4, 20, 4, 16, 9, 16, 9, 20, 14, 20, 14, 5, 14},
                pen);
            break;
          case 3:
            c.drawCircle(12, 12, 8, pen);
            c.drawCircle(12, 12, 3, pen);
            for (int i = 0; i < 4; i++) {
              c.drawLine(12, 1, 12, 6, pen);
              c.rotate(90, 12, 12);
            }
            break;
          case 4:
            c.drawCircle(12, 6, 3, pen);
            c.drawArc(6, 12, 18, 24, 180, 180, false, pen);
            for (int i = 0; i < 2; i++) {
              c.drawCircle(4, 9, 2, pen);
              c.drawArc(0, 14, 8, 22, 180, 90, false, pen);
              c.scale(-1, 1, 12, 12);
            }
            break;
          case 5:
            c.drawLines(
                new float[] {
                  3, 15, 8, 10, 8, 10, 16, 18, 16, 18, 21, 13, 3, 15, 3, 9, 21, 13, 21, 9, 3, 9, 8,
                  6, 8, 6, 16, 14, 16, 14, 21, 9
                },
                pen);
            break;
          case 6:
            c.drawRoundRect(2, 7, 22, 20, 2, 2, pen);
            c.drawLines(
                new float[] {
                  8, 7, 8, 4, 8, 4, 16, 4, 16, 4, 16, 7, 2, 12, 22, 12, 9, 12, 9, 15, 15, 12, 15, 15
                },
                pen);
            break;
          case 7:
            c.drawCircle(12, 7, 4, pen);
            c.drawArc(4, 14, 20, 28, 180, 180, false, pen);
            break;
          case 8:
            for (int i = 0; i < 3; i++) {
              int y = 5 + i * 7, x = i == 1 ? 16 : 8;
              c.drawLine(3, y, x - 2, y, pen);
              c.drawLine(x + 2, y, 21, y, pen);
              c.drawCircle(x, y, 2, pen);
            }
            break;
        }
      }
    };
  }

  LinearLayout navItem(int icon, String title, String detail, Runnable action) {
    boolean primary = icon == 0, tool = icon >= 6;
    int color = primary ? ink : Color.WHITE;
    LinearLayout item = new LinearLayout(this);
    item.setGravity(Gravity.CENTER);
    item.setPadding(dp(9), 0, dp(9), 0);
    android.graphics.drawable.GradientDrawable shape =
        new android.graphics.drawable.GradientDrawable();
    shape.setColor(primary ? lime : tool ? 0xaa10161b : 0xe8131b21);
    shape.setCornerRadius(dp(7));
    shape.setStroke(Math.max(1, dp(1)), primary ? 0xffffd786 : 0x38ffffff);
    item.setBackground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x55ffffff), shape, null));
    item.setOnClickListener(v -> action.run());
    item.setFocusable(true);
    item.setContentDescription(title + " " + detail);
    int side = dp(tool ? 16 : 21);
    item.addView(symbol(icon, primary ? ink : tool ? Color.WHITE : lime), side, side);
    LinearLayout words = new LinearLayout(this);
    words.setOrientation(1);
    words.setPadding(dp(tool ? 6 : 10), 0, 0, 0);
    words.addView(navText(title, tool ? 13 : 15, color, true), -1, dp(tool ? 18 : 20));
    if (!detail.isEmpty())
      words.addView(navText(detail, 11, primary ? 0xff493413 : 0xffc1ccd3, false), -1, dp(16));
    item.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
    return item;
  }

  LinearLayout navRow(int height, int gap) {
    LinearLayout row = new LinearLayout(this);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(height));
    lp.topMargin = dp(gap);
    menu.addView(row, lp);
    return row;
  }

  void column(LinearLayout row, View v) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
    if (row.getChildCount() > 0) lp.leftMargin = dp(9);
    row.addView(v, lp);
  }

  void home(String msg) {
    stopGame();
    mode = -1;
    page(true);
    int width = getResources().getDisplayMetrics().widthPixels;
    int pad = Math.max(dp(16), (width - dp(920)) / 2);
    menu.setPadding(pad, dp(12), pad, dp(16));
    LinearLayout bar = navRow(46, 0);
    TextView brand = navText("OPENFIGHT", 22, Color.WHITE, true);
    brand.setTypeface(Typeface.create("sans-serif-black", Typeface.ITALIC));
    brand.setLetterSpacing(.04f);
    bar.addView(brand, new LinearLayout.LayoutParams(0, -1, 1));
    int toolWidth = Math.min(dp(121), Math.round((width - 2 * pad) * .225f));
    for (View tool :
        new View[] {
          navItem(6, "Armory", Battle.guns[gun], () -> armory(gun)),
          navItem(7, "Career", xp() + " XP", this::profile),
          navItem(8, "Settings", "", this::settings)
        }) {
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(toolWidth, -1);
      lp.leftMargin = dp(6);
      bar.addView(tool, lp);
    }
    menu.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
    if (!msg.isEmpty()) {
      TextView m = label(msg, 14, Color.WHITE);
      m.setBackgroundColor(0xe410161b);
      m.setGravity(17);
    }
    LinearLayout groups = navRow(23, 7);
    for (String group : new String[] {"TRAINING", "LOCAL WI-FI", "SOLO MISSIONS"}) {
      TextView heading = navText(group, 11, Color.WHITE, true);
      heading.setLetterSpacing(.12f);
      heading.setShadowLayer(4, 0, 1, ink);
      column(groups, heading);
    }
    int h = getResources().getDisplayMetrics().heightPixels < dp(330) ? 52 : 61;
    LinearLayout first = navRow(h, 3);
    column(
        first,
        navItem(
            0,
            "Camera range",
            "Aim at red or blue",
            () -> {
              aiPractice = false;
              request(3);
            }));
    column(first, navItem(1, "1v1 duel", "Play a friend", this::duel));
    column(first, navItem(2, "Campaign", "Clear drone sectors", () -> missions(false)));
    LinearLayout second = navRow(h, 7);
    column(
        second,
        navItem(
            3,
            "Practice room",
            "Train on targets",
            () -> {
              practiceGun = gun;
              practiceMenu();
            }));
    column(second, navItem(4, "Group match", "2v2, 4v4 or free for all", this::squads));
    column(second, navItem(5, "Survival", "Endless drone waves", () -> missions(true)));
  }

  Practice practice;
  boolean practiceCamera, practiceGyro;
  int drill, practiceGun;

  boolean cameraView() {
    return practice == null ? ar : practiceCamera;
  }

  void practiceMenu() {
    page(false);
    label("PRACTICE ROOM", 26, lime);
    LinearLayout drills = new LinearLayout(this);
    menu.addView(drills);
    for (int i = 0; i < 3; i++) {
      final int k = i;
      TextView choice = new TextView(this);
      choice.setText(Practice.names[i]);
      choice.setTextSize(14);
      choice.setGravity(17);
      choice.setTypeface(Typeface.DEFAULT_BOLD);
      choice.setTextColor(k == drill ? ink : Color.WHITE);
      choice.setBackgroundColor(k == drill ? lime : 0xe4262929);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1);
      lp.rightMargin = dp(4);
      drills.addView(choice, lp);
      choice.setOnClickListener(
          v -> {
            drill = k;
            practiceMenu();
          });
    }
    label(
        drill == 0
            ? "Three fixed targets. Center 10, inner ring 5, outer ring 2."
            : drill == 1
                ? "Follow a moving target. Hold fire to train your tracking."
                : "Hit each target before it moves. Personal best   "
                    + prefs.getInt("practice60", 0)
                    + " pts.",
        15,
        ice);
    button(
        "WEAPON    /    " + Battle.guns[practiceGun].toUpperCase() + "    ›",
        0xe4262929,
        () -> {
          practiceGun = (practiceGun + 1) % Battle.guns.length;
          practiceMenu();
        });
    button(
        "VIEW    /    " + (practiceCamera ? "LIVE CAMERA" : "TRAINING YARD") + "    ›",
        0xe4262929,
        () -> {
          practiceCamera = !practiceCamera;
          practiceMenu();
        });
    button(
        practiceGyro
            ? "GYRO    /    Tilt to aim, press Fire"
            : "TOUCH    /    Drag to aim, press Fire",
        0xe4262929,
        () -> {
          practiceGyro = !practiceGyro;
          practiceMenu();
        });
    button("START PRACTICE", lime, this::beginPractice);
    button("BACK", 0xe4262929, () -> home(""));
  }

  void beginPractice() {
    practice = new Practice(drill, now());
    if (practiceCamera) request(0);
    else launch(0);
  }

  void practiceResults() {
    Practice p = practice;
    if (p == null || !playing) return;
    stopGame();
    mode = -1;
    page(false);
    label(Practice.names[p.drill] + "    /    " + Battle.guns[practiceGun], 24, lime);
    label(p.score + " PTS    •    " + p.accuracy() + "% ACCURACY", 24, Color.WHITE);
    label(
        p.hits
            + " / "
            + p.shots
            + " hits     •     "
            + p.bulls
            + " bullseyes     •     "
            + p.best
            + " best streak",
        16,
        ice);
    if (p.expired) {
      int prior = prefs.getInt("practice60", 0);
      prefs.edit().putInt("practice60", Math.max(prior, p.score)).apply();
      label(p.score > prior ? "NEW PERSONAL BEST" : "BEST   " + prior + " PTS", 15, lime);
    }
    button("RETRY", lime, this::beginPractice);
    button("CHANGE DRILL", 0xe4262929, this::practiceMenu);
    button("HOME", 0xe4262929, () -> home(""));
  }

  void missions(boolean endless) {
    infinite = endless;
    page(false);
    label(endless ? "SURVIVAL" : "CAMPAIGN", 32, Color.WHITE);
    label(
        endless
            ? "Survive as many waves as you can. Best score  " + prefs.getInt("endless", 0)
            : "Clear three waves per sector. Destroy the boss to unlock the next.",
        16,
        ice);
    if (!endless)
      for (int i = 0; i < 5; i++) {
        final int k = i;
        button(
            "0"
                + (k + 1)
                + "    "
                + Battle.sectors[k]
                + "    "
                + (k > unlocked ? "LOCKED" : prefs.getInt("stage" + k, 0) + " pts"),
            k == stage ? lime : 0xe4262929,
            () -> {
              if (k <= unlocked) {
                stage = k;
                missions(false);
              } else Toast.makeText(this, "Clear the previous sector", 0).show();
            });
      }
    label(
        aim
            ? "Move phone to aim, hold FIRE. Tap a drone if gyro is unavailable."
            : "Touch and hold on drones to fire. EMP freezes attacks. Tap ammo to reload.",
        15,
        Color.WHITE);
    button(
        ar ? "VIEW   /   LIVE CAMERA" : "VIEW   /   TRAINING YARD",
        0xe4262929,
        () -> {
          ar = !ar;

          missions(infinite);
        });
    button("DEPLOY   •   " + Battle.guns[gun], lime, this::startSolo);
    button("BACK", 0xe4262929, () -> home(""));
  }

  void startSolo() {
    if (ar) request(0);
    else launch(0);
  }

  int buttonOpacity = 100;

  int faded(int color) {
    return (color & 0xffffff) | ((((color >>> 24) * buttonOpacity + 50) / 100) << 24);
  }

  void drawControl(Canvas c, Paint paint, float x, float y, float r, String text, boolean active) {
    boolean fire = text.equals("FIRE"),
        scope = text.equals("AIM"),
        left = text.equals("L"),
        lean = left || text.equals("R");
    int fg = faded(active ? ink : fire ? lime : Color.WHITE);
    c.save();
    c.translate(x, y);
    c.scale(r / 32f, r / 32f);
    paint.setStyle(Paint.Style.FILL);
    paint.setColor(faded(active ? 0xf6f4bd55 : 0xae0c141b));
    c.drawCircle(0, 0, 31, paint);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(fire ? 2.2f : 1.4f);
    paint.setColor(faded(active || fire ? lime : 0xbad7e3e9));
    c.drawCircle(0, 0, 30, paint);
    paint.setStrokeWidth(2.6f);
    paint.setColor(fg);
    if (scope) {
      c.save();
      c.translate(0, -6);
      c.drawCircle(0, 0, 11, paint);
      for (int i = 0; i < 4; i++) {
        c.drawLine(0, -16, 0, -6, paint);
        c.rotate(90);
      }
      c.drawCircle(0, 0, 1, paint);
      c.restore();
    } else if (fire) {
      c.save();
      c.translate(0, -7);
      c.rotate(32);
      c.drawRoundRect(-5, -13, 5, 6, 5, 5, paint);
      paint.setStyle(Paint.Style.FILL);
      c.drawRect(-6, -3, 6, 9, paint);
      c.drawRect(-6, 11, 6, 14, paint);
      c.restore();
    } else if (lean) {
      c.save();
      if (!left) c.scale(-1, 1);
      c.drawLine(7, -17, 7, 7, paint);
      c.drawCircle(-7, -12, 5, paint);
      c.drawLine(-6, -6, 1, 7, paint);
      c.drawLine(-5, -3, -14, 3, paint);
      c.restore();
    }
    paint.setStyle(Paint.Style.FILL);
    paint.setTextSize(lean ? 14 : fire ? 10 : scope ? 11 : 13);
    c.drawText(text, 0, lean ? 22 : scope || fire ? 19 : 5, paint);
    c.restore();
  }

  void opacitySettings() {
    page(false);
    TextView title = label("BUTTON OPACITY    /    " + buttonOpacity + "%", 24, lime);
    View sample =
        new View(this) {
          final Paint preview = new Paint(Paint.ANTI_ALIAS_FLAG);

          protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (scene != null) {
              float scale = Math.max((float) w / scene.getWidth(), (float) h / scene.getHeight());
              c.save();
              c.translate(
                  (w - scene.getWidth() * scale) * .5f, (h - scene.getHeight() * scale) * .5f);
              c.scale(scale, scale);
              c.drawBitmap(scene, 0, 0, null);
              c.restore();
            }
            preview.setTextAlign(Paint.Align.CENTER);
            preview.setTypeface(Typeface.DEFAULT_BOLD);
            drawControl(c, preview, w * .15f, h * .5f, dp(28), "AIM", false);
            drawControl(c, preview, w * .39f, h * .5f, dp(22), "L", false);
            drawControl(c, preview, w * .59f, h * .5f, dp(22), "R", true);
            drawControl(c, preview, w * .84f, h * .5f, dp(36), "FIRE", false);
          }
        };
    menu.addView(sample, new LinearLayout.LayoutParams(-1, dp(99)));
    SeekBar slider = new SeekBar(this);
    slider.setContentDescription("Gameplay button opacity");
    slider.setMin(10);
    slider.setMax(100);
    slider.setProgress(buttonOpacity);
    slider.setProgressTintList(android.content.res.ColorStateList.valueOf(lime));
    slider.setThumbTintList(android.content.res.ColorStateList.valueOf(lime));
    slider.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar bar, int value, boolean user) {
            buttonOpacity = value;
            title.setText("BUTTON OPACITY    /    " + value + "%");
            sample.invalidate();
            prefs.edit().putInt("buttonOpacity", value).apply();
          }

          public void onStartTrackingTouch(SeekBar bar) {}

          public void onStopTrackingTouch(SeekBar bar) {}
        });
    menu.addView(slider, new LinearLayout.LayoutParams(-1, dp(48)));
    LinearLayout ends = new LinearLayout(this);
    menu.addView(ends);
    for (int side = 0; side < 2; side++) {
      TextView endpoint = new TextView(this);
      endpoint.setText(side == 0 ? "10%    •    Faint" : "100%    •    Original");
      endpoint.setTextColor(ice);
      endpoint.setGravity(side == 0 ? Gravity.LEFT : Gravity.RIGHT);
      ends.addView(endpoint, new LinearLayout.LayoutParams(0, -2, 1));
    }
    button(
        "RESET TO 100%",
        0xe4262929,
        () -> {
          buttonOpacity = 100;
          prefs.edit().putInt("buttonOpacity", 100).apply();
          slider.setProgress(100);
          title.setText("BUTTON OPACITY    /    100%");
          sample.invalidate();
        });
    button("DONE", lime, this::settings);
  }

  int report(int id) {
    return id < 3 ? id : 17 + id - 3;
  }

  int reloadSound(int id) {
    return id < 3 ? 8 + 3 * id : 19 + 3 * (id - 3);
  }

  void armory(int selected) {
    page(false);
    label("ARMORY     /     " + (selected >= 3 ? "PISTOLS" : "LONG GUNS"), 23, lime);
    LinearLayout row = new LinearLayout(this);
    menu.addView(row);
    for (int i = 0; i < Battle.guns.length; i++) {
      final int k = i;
      TextView tab = new TextView(this);
      tab.setGravity(17);
      tab.setTextSize(14);
      tab.setTypeface(Typeface.DEFAULT_BOLD);
      tab.setText(Battle.guns[k].toUpperCase());
      tab.setBackgroundColor(k == selected ? lime : 0xdb202525);
      tab.setTextColor(k == selected ? ink : Color.WHITE);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(43), 1);
      lp.rightMargin = dp(3);
      row.addView(tab, lp);
      tab.setOnClickListener(v -> armory(k));
    }
    LinearLayout rack = new LinearLayout(this);
    rack.setGravity(16);
    rack.setBackgroundColor(0xc7111618);
    menu.addView(rack, new LinearLayout.LayoutParams(-1, dp(150)));
    ImageView picture = new ImageView(this);
    picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
    picture.setContentDescription(Battle.guns[selected] + " side view");
    try (InputStream in = getAssets().open("armory" + selected + ".png")) {
      picture.setImageBitmap(BitmapFactory.decodeStream(in));
    } catch (IOException ignored) {
    }
    rack.addView(picture, new LinearLayout.LayoutParams(0, -1, 2));
    TextView stats = new TextView(this);
    stats.setTextColor(ice);
    stats.setTextSize(15);
    stats.setTypeface(Typeface.DEFAULT_BOLD);
    stats.setGravity(16);
    String[] roles = {"Carbine", "Compact SMG", "Heavy rifle", "Light pistol", "Heavy pistol"};
    stats.setText(
        roles[selected].toUpperCase()
            + "\n"
            + Battle.mag[selected]
            + " rounds    /    "
            + Battle.damage[selected]
            + " DMG\n"
            + Battle.load[selected] / 1000f
            + " s reload\n"
            + (selected == gun ? "EQUIPPED" : "Tap to hear shot"));
    rack.addView(stats, new LinearLayout.LayoutParams(0, -1, 1));
    rack.setOnClickListener(v -> fx(report(selected)));
    LinearLayout actions = new LinearLayout(this);
    menu.addView(actions);
    for (int i = 0; i < 3; i++) {
      final int index = i;
      TextView action = new TextView(this);
      action.setText(
          i == 0 ? (gun == selected ? "EQUIPPED" : "EQUIP") : i == 1 ? "TRY IN RANGE" : "SETTINGS");
      action.setBackgroundColor(i == 0 ? lime : 0xe4262929);
      action.setTextColor(i == 0 ? ink : Color.WHITE);
      action.setTextSize(15);
      action.setTypeface(Typeface.DEFAULT_BOLD);
      action.setGravity(17);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(45), 1);
      lp.rightMargin = dp(3);
      lp.topMargin = dp(5);
      actions.addView(action, lp);
      action.setOnClickListener(
          v -> {
            if (index == 0) {
              gun = selected;
              prefs.edit().putInt("gun", gun).apply();
              fx(report(gun));
              armory(gun);
            } else if (index == 1) {
              practiceGun = selected;
              practiceMenu();
            } else settings();
          });
    }
    button("BACK TO LOBBY", 0xe4262929, () -> home(""));
  }

  void settings() {
    page(false);
    label("SETTINGS", 30, Color.WHITE);
    button("ARMORY    /    " + Battle.guns[gun].toUpperCase(), lime, () -> armory(gun));
    button(
        "LONG GUNS    /    Kestrel • Wasp • Hammer", 0xe4262929, () -> armory(gun < 3 ? gun : 0));
    button("PISTOLS    /    Lynx • Viper", 0xe4262929, () -> armory(gun >= 3 ? gun : 3));
    int choice = prefs.getInt("dot" + gun, 0);
    button(
        "SIGHT COLOR    /    " + colors[choice],
        0xe4262929,
        () -> {
          prefs.edit().putInt("dot" + gun, (choice + 1) % dots.length).apply();
          settings();
        });
    button("GRAPHICS    /    " + Performance.names[quality], 0xe4262929, this::graphics);
    button("BUTTON OPACITY    /    " + buttonOpacity + "%", 0xe4262929, this::opacitySettings);
    label("WORKSHOP    /    " + credits + " CR", 16, lime);
    button(
        "Damage +"
            + power
            + "    /    "
            + (power >= 3 ? "MAX" : "Upgrade  " + ((power + 1) * 100) + " CR"),
        0xe4262929,
        () -> upgrade(true));
    button(
        "Armor +"
            + (shield * 10)
            + "    /    "
            + (shield >= 3 ? "MAX" : "Upgrade  " + ((shield + 1) * 75) + " CR"),
        0xe4262929,
        () -> upgrade(false));
    label("CONTROLS & AUDIO", 16, ice);
    button(
        "AIM BUTTON    /    " + (holdAim ? "HOLD" : "TOGGLE"),
        lime,
        () -> {
          holdAim = !holdAim;
          prefs.edit().putBoolean("holdAim", holdAim).apply();
          settings();
          menu.post(
              () -> {
                if (menu.getParent() instanceof ScrollView)
                  ((ScrollView) menu.getParent()).fullScroll(View.FOCUS_DOWN);
              });
        });
    button(
        "AIM    /    " + (aim ? "GYROSCOPE" : "TOUCH"),
        0xe4262929,
        () -> {
          aim = !aim;
          prefs.edit().putBoolean("cameraAim", aim).apply();
          settings();
        });
    button(
        "SOUND    /    " + (sound ? "ON" : "OFF"),
        0xe4262929,
        () -> {
          sound = !sound;
          prefs.edit().putBoolean("sound", sound).apply();
          fx(5);
          settings();
        });
    button(
        "MUSIC    /    " + (musicOn ? "ON" : "OFF"),
        0xe4262929,
        () -> {
          musicOn = !musicOn;
          prefs.edit().putBoolean("music", musicOn).apply();
          if (music != null) {
            if (musicOn) music.start();
            else music.pause();
          }
          settings();
        });
    button("BACK", lime, () -> home(""));
  }

  void upgrade(boolean offense) {
    int level = offense ? power : shield;
    if (level >= 3) return;
    int price = (level + 1) * (offense ? 100 : 75);
    if (credits < price) {
      Toast.makeText(this, "Destroy drones to earn credits", 0).show();
      return;
    }
    credits -= price;
    if (offense) power++;
    else shield++;
    prefs.edit().putInt("credits", credits).putInt("power", power).putInt("shield", shield).apply();
    fx(6);
    settings();
  }

  volatile Squad.State board;
  volatile Squad squad;
  volatile long badgeSample;
  int format = 2, rule = Squad.AI;
  String joinIP, pendingDuelAddress;

  String codes() {
    return hostCode(true);
  }

  String hostCode(boolean group) {
    String ip = LanRoute.address(this);
    byte[] b = Room.ipv4(ip);
    if (b == null) return "No local IPv4 found. Check Wi-Fi and reopen the room.";
    return (group ? Room.groupCode(b) : Room.code(b, shirt, aiDuel)) + "    /    " + ip;
  }

  void joinEntry(EditText field, boolean group) {
    if (!group && "Connecting…".contentEquals(status.getText())) return;
    String value = Room.clean(field.getText().toString());
    String groupHost = Room.groupAddress(value), duelHost = Room.address(value);
    if (groupHost != null) {
      joinIP = groupHost;
      request(4);
      return;
    }
    if (duelHost != null) {
      aiDuel = Room.ai(value);
      shirt = (Integer.parseInt(value) & 1) == 1;
    } else if (Room.ipv4(value) == null) {
      field.setError("Enter 8 digits or a private IPv4 address");
      return;
    } else if (group) {
      joinIP = value;
      request(4);
      return;
    } else duelHost = value;
    if (group) {
      pendingDuelAddress = duelHost;
      request(2);
      return;
    }
    status.setText("Connecting…");
    connect(duelHost);
  }

  void roomInput(EditText f) {
    f.setKeyListener(
        android.text.method.DigitsKeyListener.getInstance("0123456789. -٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹"));
    f.setSingleLine(true);
    f.setHint("8 digits or 192.168.1.5");
  }

  void squads() {
    page(false);
    label("MULTIPLAYER    /    LOCAL WI-FI", 24, lime);
    button("JOIN WITH ROOM CODE", 0xff354147, this::joinSquad);
    label("HOST A MATCH", 15, ice);
    LinearLayout choices = new LinearLayout(this);
    menu.addView(choices);
    for (int k : new int[] {2, 4, 0}) {
      TextView tab = new TextView(this);
      tab.setText(k == 0 ? "FREE FOR ALL" : k + "v" + k);
      tab.setGravity(17);
      tab.setTextSize(15);
      tab.setTypeface(Typeface.DEFAULT_BOLD);
      tab.setTextColor(k == format ? ink : Color.WHITE);
      tab.setBackgroundColor(k == format ? lime : 0xe4262929);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1);
      lp.rightMargin = dp(3);
      choices.addView(tab, lp);
      tab.setOnClickListener(
          v -> {
            format = k;
            rule = Squad.AI;
            squads();
          });
    }
    Squad.State config = new Squad.State(format, rule);
    button(
        "TARGET    /    " + config.rule() + "     ›",
        0xe4262929,
        () -> {
          rule =
              rule == Squad.AI
                  ? (format == 0 ? Squad.BADGE : Squad.COLOR)
                  : rule == Squad.COLOR ? Squad.BADGE : Squad.AI;
          squads();
        });
    label(
        (format == 0 ? "2–8 players" : format * 2 + " players • alternating Red and Blue")
            + "    /    First to "
            + config.goal()
            + " points. "
            + instructions(config),
        15,
        ice);
    button(
        "HOST   /   " + config.title(),
        lime,
        () -> {
          joinIP = null;
          request(4);
        });
    button("BACK", 0xe4262929, () -> home(""));
  }

  String instructions(Squad.State s) {
    if (s.teamAI())
      return "Wear your own clothes. Scan one assigned rival before play. Similar outfits can"
          + " confuse team matching. Only clothing colors are shared.";
    return s.target == Squad.BADGE
        ? "Wear your assigned numbered badge upright."
        : s.target == Squad.COLOR
            ? "Wear your team color. Aim at the opposite color."
            : "Keep one willing player in view. AI cannot distinguish bystanders. Head +2, body"
                + " +1.";
  }

  void joinSquad() {
    page(false);
    label("JOIN MATCH", 26, lime);
    label("Enter the room code or host’s Wi-Fi address. Keep the host room open.", 16, ice);
    EditText input = new EditText(this);
    roomInput(input);
    menu.addView(input);
    button("CONNECT", lime, () -> joinEntry(input, true));
    button("BACK", 0xe4262929, this::squads);
  }

  void startRoom() {
    int e = epoch;
    page(false);
    label("Connecting…", 22, ice);
    button("CANCEL", lime, () -> home(""));
    squad =
        new Squad(
            joinIP == null ? format : -1,
            rule,
            callsign(),
            new Squad.Listener() {
              public void update(Squad.State s) {
                ui.post(
                    () -> {
                      if (e == epoch) roomUpdate(s);
                    });
              }

              public void error(String msg) {
                ui.post(
                    () -> {
                      if (e == epoch) home(msg);
                    });
              }
            });
    squad.open(joinIP, (socket, peer) -> LanRoute.route(this, socket, peer));
  }

  void roomUpdate(Squad.State s) {
    Squad.State prev = board;
    board = s;
    if (prev != null && prev.phase == Squad.LIVE && hud != null && playing) {
      int i = s.self, delta = s.points[i] - prev.points[i];
      if (delta > 0) hud.confirmed(delta);
    }
    if (s.phase == Squad.WAIT) {
      page(false);
      label(
          s.title() + "    /    " + s.count() + " OF " + s.capacity() + "    /    " + s.rule(),
          22,
          lime);
      if (s.self == 0) label(codes(), 19, Color.WHITE);
      if (s.teamAI()) label("YOU   #" + (s.self + 1) + "   /   " + s.team(s.self), 17, Color.WHITE);
      label(instructions(s), 15, ice);
      if (s.self == 0 && s.full()) button("START MATCH", lime, () -> squad.start());
      else label(s.self == 0 ? "Waiting for players…" : "Waiting for host…", 16, ice);
      button("LEAVE ROOM", 0xe4262929, () -> home(""));
      label(s.roster(), 16, Color.WHITE);
    } else if (s.phase == Squad.WARM && !playing) {
      badgeSample = 0;
      startWhenVisible();
    } else if (s.phase == Squad.DONE) {
      boolean won = s.score(s.self) >= s.goal();
      int gain = s.points[s.self] * 5 + (won ? 50 : 0);
      prefs
          .edit()
          .putInt("xp", xp() + gain)
          .putInt("groupWins", prefs.getInt("groupWins", 0) + (won ? 1 : 0))
          .apply();
      stopGame();
      mode = -1;
      page(false);
      fx(won ? 6 : 7);
      label((won ? "VICTORY" : "DEFEAT") + "    /    " + s.title(), 27, lime);
      label(s.scoreLine() + "    /    +" + gain + " XP", 19, Color.WHITE);
      button("MULTIPLAYER", lime, this::squads);
      button("HOME", 0xe4262929, () -> home(""));
      label(s.roster(), 17, ice);
    }
  }

  boolean aiDuel, aiPractice;
  volatile Detector detector;

  boolean usingAI() {
    if (mode == 4) return board != null && board.target == Squad.AI;
    return mode == 3 ? aiPractice : (mode == 1 || mode == 2) && aiDuel;
  }

  int protocol() {
    return aiDuel ? 0x50544734 : shirt ? 0x50544733 : 0x50544732;
  }

  void duel() {
    page(false);
    label("WI-FI DUEL", 31, Color.WHITE);
    button(
        "AI PRACTICE    /    ONE PHONE",
        0xe4262929,
        () -> {
          aiPractice = true;
          request(3);
        });
    label(
        "AI needs one willing player in view. First to 10 points. Use the same trusted Wi-Fi on"
            + " both phones. Enter the host’s room code to match target mode automatically.",
        16,
        Color.WHITE);
    button(
        aiDuel
            ? "TARGET   /   AI PLAYER"
            : shirt ? "TARGET   /   SHIRT COLOR" : "TARGET   /   PRINTED BADGE",
        0xe4262929,
        () -> {
          if (aiDuel) {
            aiDuel = false;
            shirt = false;
          } else if (shirt) aiDuel = true;
          else shirt = true;
          duel();
        });
    label(
        aiDuel
            ? "One consenting player in view. No special shirt. Body +1, head +2. AI cannot"
                + " identify players or exclude bystanders."
            : shirt
                ? "Host wears solid red, guest wears solid blue. Avoid similar colors nearby. Color"
                    + " detection can misidentify objects."
                : "Print the OpenFight badges. Host wears A, guest wears B. Keep them upright and"
                    + " flat.",
        16,
        ice);
    label(
        "Stay still in a clear space. Aim at the chest and fire on green. Camera images stay on"
            + " your device.",
        15,
        Color.WHITE);
    button("HOST   /   " + (aiDuel ? "AI" : shirt ? "RED" : "A"), lime, () -> request(1));
    button("JOIN   /   " + (aiDuel ? "AI" : shirt ? "BLUE" : "B"), 0xe4262929, () -> request(2));
    button("BACK", 0xe4262929, () -> home(""));
  }

  void results() {
    Battle b = game;
    int gain =
        award(
            b.kills * 5 + (b.win ? 50 : 0),
            b.win,
            false,
            b.score,
            infinite ? "Survival" : Battle.sectors[stage]);
    int e = epoch;
    playing = false;
    fx(b.win ? 6 : 7);
    String key = infinite ? "endless" : "stage" + stage;
    int prev = prefs.getInt(key, 0);
    if (b.win) unlocked = Math.max(unlocked, Math.min(4, stage + 1));
    prefs.edit().putInt(key, Math.max(prev, b.score)).putInt("level", unlocked).apply();
    ui.post(
        () -> {
          if (e != epoch) return;
          stopGame();
          mode = -1;
          page(false);
          label(b.win ? (stage == 4 ? "CAMPAIGN CLEAR" : "SECTOR CLEAR") : "SIGNAL LOST", 32, lime);
          label(
              (infinite ? "Survival" : Battle.sectors[stage])
                  + "   /   "
                  + b.cleared
                  + " waves cleared",
              17,
              ice);
          label(
              b.score + " PTS  /  +" + (b.kills * 10) + " CR    /    +" + gain + " XP",
              25,
              Color.WHITE);
          label(
              b.kills
                  + " kills     "
                  + (100 * b.hits / Math.max(1, b.shots))
                  + "% accuracy     ×"
                  + b.bestCombo
                  + " combo",
              16,
              Color.WHITE);
          if (b.score > prev) label("NEW PERSONAL BEST", 14, ice);
          if (b.win && stage < 4)
            button(
                "NEXT SECTOR",
                lime,
                () -> {
                  stage++;
                  startSolo();
                });
          button("REPLAY", 0xe4262929, this::startSolo);
          button("HANGAR", 0xe4262929, () -> home(""));
        });
  }

  int pending;

  void request(int m) {
    pending = m;
    if (checkSelfPermission("android.permission.CAMERA") != 0)
      requestPermissions(new String[] {"android.permission.CAMERA"}, 1);
    else launch(m);
  }

  public void onRequestPermissionsResult(int r, String[] p, int[] g) {
    if (g.length > 0 && g[0] == 0) launch(pending);
    else home("Enable camera access to play.");
  }

  void launch(int m) {
    mode = m;
    if (m == 2 && pendingDuelAddress != null) {
      String addr = pendingDuelAddress;
      pendingDuelAddress = null;
      page(false);
      label("JOIN DUEL", 26, lime);
      status = label("Connecting…", 16, ice);
      button("CANCEL", 0xe4262929, () -> home(""));
      connect(addr);
      return;
    }
    if (m == 4) {
      startRoom();
      return;
    }
    if (m == 0 || m == 3) {
      play();
      return;
    }
    menu.removeAllViews();
    label(
        m == 1
            ? (aiDuel ? "HOST   /   AI" : shirt ? "HOST   /   RED" : "HOST   /   A")
            : (aiDuel ? "JOIN   /   AI" : shirt ? "JOIN   /   BLUE" : "JOIN   /   B"),
        32,
        lime);
    if (m == 1) {
      label("ROOM CODE     /     Wi-Fi address", 16, ice);
      label(hostCode(false), 22, Color.WHITE);
      status = label("Waiting for player B…", 17, Color.WHITE);
      connect(null);
    } else {
      label("Enter room code or Wi-Fi address", 16, ice);
      EditText ip = new EditText(this);
      roomInput(ip);
      menu.addView(ip);
      status = label("", 16, ice);
      button("CONNECT", lime, () -> joinEntry(ip, false));
    }
    button("CANCEL", 0xff24364a, () -> home(""));
  }

  DataInputStream handshake(Socket s, int expected) throws IOException {
    s.setTcpNoDelay(true);
    s.setSoTimeout(4000);
    DataInputStream in = new DataInputStream(s.getInputStream());
    DataOutputStream out = new DataOutputStream(s.getOutputStream());
    out.writeInt(expected);
    out.flush();
    if (in.readInt() != expected) throw new ProtocolException();
    s.setSoTimeout(12000);
    return in;
  }

  void connect(String addr) {
    int e = epoch, expected = protocol();
    new Thread(
            () -> {
              Socket active = null;
              ServerSocket listening = null;
              try {
                DataInputStream in;
                if (addr == null) {
                  listening = new ServerSocket();
                  listening.setReuseAddress(true);
                  listening.bind(new InetSocketAddress(37829));
                  if (e != epoch) return;
                  server = listening;
                  if (e != epoch) return;
                  while (true) {
                    active = listening.accept();
                    if (e != epoch) return;
                    try {
                      in = handshake(active, expected);
                      break;
                    } catch (IOException mismatch) {
                      active.close();
                      active = null;
                      ui.post(
                          () -> {
                            if (e == epoch && status != null && !playing)
                              status.setText("Join failed. Room still open. Retry with this code.");
                          });
                    }
                  }
                  listening.close();
                } else {
                  byte[] raw = Room.ipv4(addr);
                  if (raw == null) throw new IOException();
                  InetAddress ip = InetAddress.getByAddress(raw);
                  active = new Socket();
                  LanRoute.route(this, active, ip);
                  active.connect(new InetSocketAddress(ip, 37829), 6500);
                  in = handshake(active, expected);
                }
                if (e != epoch) return;
                socket = active;
                ui.post(
                    () -> {
                      if (e == epoch) {
                        ping(e);
                        startWhenVisible();
                      }
                    });
                while (e == epoch) {
                  int v = in.readUnsignedByte();
                  if (v == 255) continue;
                  ui.post(
                      () -> {
                        if (e != epoch || !playing) return;
                        if (mode == 1 && (v == 200 || (aiDuel && v == 201)))
                          point(false, v == 201 ? 2 : 1);
                        else if (mode == 2 && v <= 120) {
                          int before = me, oldRival = them;
                          me = v % 11;
                          them = v / 11;
                          duelFeedback(before, oldRival);
                          finishRound();
                        }
                      });
                }

              } catch (Exception ex) {
                ui.post(
                    () -> {
                      if (e == epoch && (!playing || Math.max(me, them) < 10)) home(Room.error(ex));
                    });
              } finally {
                try {
                  if (listening != null) listening.close();
                } catch (IOException ignored) {
                }
                try {
                  if (active != null) active.close();
                } catch (IOException ignored) {
                }
              }
            },
            "OpenFight duel")
        .start();
  }

  void ping(int e) {
    if (e == epoch) {
      send(255);
      ui.postDelayed(() -> ping(e), 1500);
    }
  }

  void send(int v) {
    Socket s = socket;
    tx.execute(
        () -> {
          try {
            if (s != null) s.getOutputStream().write(v);
          } catch (IOException ignored) {
          }
        });
  }

  long remote;

  void point(boolean local) {
    point(local, 1);
  }

  void duelFeedback(int before, int rival) {
    if (hud == null) return;
    if (me > before) hud.confirmed(me - before);
    if (them > rival) hud.taken((them - rival) * 10, (10 - them) * 10);
  }

  void point(boolean local, int amount) {
    int before = me, rival = them;
    if (!local && now() - remote < 300) return;
    if (local) me = Math.min(10, me + amount);
    else {
      them = Math.min(10, them + amount);
      remote = now();
    }
    duelFeedback(before, rival);
    send(me * 11 + them);
    finishRound();
  }

  void finishRound() {
    if (playing && Math.max(me, them) >= 10) {
      int gain = award(me * 5 + (me > them ? 50 : 0), me > them, true, 0, "");
      playing = false;
      int e = epoch;
      ui.postDelayed(
          () -> {
            if (e == epoch)
              home(
                  (me > them ? "Victory" : "Defeat")
                      + "   "
                      + me
                      + " : "
                      + them
                      + "   /   +"
                      + gain
                      + " XP");
          },
          1100);
    }
  }

  void play() {
    int e = epoch;
    playing = true;
    me = them = shots = fps = 0;
    seen = frame = last = hit = flash = stamp = remote = 0;
    start = now();
    dx = dy = swayX = swayY = 0;
    displayRotation = getWindowManager().getDefaultDisplay().getRotation();
    game = new Battle(infinite ? 0 : stage, practice != null ? practiceGun : gun, infinite, start);
    optic = dots[prefs.getInt("dot" + game.gun, 0)];
    game.power = power;
    game.shield = shield;
    game.health += shield * 10;
    root = new FrameLayout(this);
    root.setBackgroundColor(ink);
    SurfaceView surface = new SurfaceView(this);
    if (mode != 0 || cameraView()) root.addView(surface);
    hud = new Hud();
    root.addView(hud.world);
    root.addView(hud.model);
    root.addView(hud);
    setContentView(root);
    heatCheck(e);
    Sensor sensor = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
    boolean motion =
        sensor != null && sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
    gyro = mode == 0 && (practice != null ? practiceGyro : aim) && motion;
    if (practice != null && practiceGyro && !gyro)
      Toast.makeText(this, "Gyro unavailable. Drag to aim or tap a target.", Toast.LENGTH_SHORT)
          .show();
    if (mode == 0 && !cameraView()) return;
    ui.postDelayed(
        () -> {
          if (epoch == e && playing && frame == 0)
            home("No camera frames. Close other camera apps and tap Camera range.");
        },
        8000);
    surface
        .getHolder()
        .addCallback(
            new SurfaceHolder.Callback() {
              public void surfaceCreated(SurfaceHolder h) {
                bg.post(() -> open(h, e));
              }

              public void surfaceChanged(SurfaceHolder h, int f, int w, int height) {}

              public void surfaceDestroyed(SurfaceHolder h) {
                bg.post(
                    () -> {
                      if (epoch == e) release();
                    });
              }
            });
  }

  void open(SurfaceHolder holder, int e) {
    open(holder, e, Performance.widths[cap() == 30 ? Math.min(quality, 1) : quality], cap(), false);
  }

  void open(SurfaceHolder holder, int e, int width, int goal, boolean safe) {
    if (e != epoch) return;
    try {
      Camera.CameraInfo info = new Camera.CameraInfo();
      int idx = 0;
      for (; idx < Camera.getNumberOfCameras(); idx++) {
        Camera.getCameraInfo(idx, info);
        if (info.facing == 0) break;
      }
      cam = Camera.open(idx);
      Camera.Parameters p = cam.getParameters();
      Camera.Size size = null;
      for (Camera.Size z : p.getSupportedPreviewSizes())
        if (size == null
            || Performance.sizeCost(z.width, z.height, width)
                < Performance.sizeCost(size.width, size.height, width)) size = z;
      p.setPreviewSize(size.width, size.height);
      p.setPreviewFormat(17);
      List<String> focus = p.getSupportedFocusModes();
      if (focus != null && focus.contains("continuous-video")) p.setFocusMode("continuous-video");
      int[] rate = safe ? null : Performance.range(p.getSupportedPreviewFpsRange(), goal);
      if (rate != null) p.setPreviewFpsRange(rate[0], rate[1]);
      cam.setParameters(p);
      Camera.Size actual = cam.getParameters().getPreviewSize();
      final int w = actual.width, h = actual.height;
      previewWidth = w;
      final int rotation =
          (info.orientation - getWindowManager().getDefaultDisplay().getRotation() * 90 + 360)
              % 360;
      cam.setDisplayOrientation(rotation);
      cam.setPreviewDisplay(holder);
      ui.post(
          () -> {
            if (e != epoch) return;
            float scale = Math.max(root.getWidth() / (float) h, root.getHeight() / (float) w);
            if (rotation % 180 == 0) {
              float z = Math.max(root.getWidth() / (float) w, root.getHeight() / (float) h);
              root.getChildAt(0)
                  .setLayoutParams(
                      new FrameLayout.LayoutParams(Math.round(w * z), Math.round(h * z), 17));
              return;
            }
            if (scale > 0)
              ((View) root.getChildAt(0))
                  .setLayoutParams(
                      new FrameLayout.LayoutParams(
                          Math.round(h * scale), Math.round(w * scale), 17));
          });
      final Squad.State group = mode == 4 ? board : null;
      final Squad link = squad;
      final int opponent = group != null ? 1 - group.self % 2 : mode == 1 ? 1 : 0;
      final boolean duel = mode != 0;
      final boolean range = mode == 3;
      final Detector ai = usingAI() ? new Detector(getAssets()) : null;
      detector = ai;
      cam.setPreviewCallbackWithBuffer(
          new Camera.PreviewCallback() {
            boolean announced;
            long lastScan;
            long then = now();
            int count, slowSeconds;
            boolean changing;

            public void onPreviewFrame(byte[] data, Camera c) {
              if (e != epoch || data == null || c != cam || changing) return;
              long t = now();
              count++;
              if (t - then >= 1000) {
                fps = (int) (count * 1000L / (t - then));
                count = 0;
                then = t;
                slowSeconds = fps < 24 ? slowSeconds + 1 : 0;
                boolean hot = (thermal >= 2 || battery.isPowerSaveMode() || saver);
                if (!safe
                    && ((hot && goal > 30)
                        || Performance.slow(fps, slowSeconds, w) && width > 640)) {
                  changing = true;
                  int next = hot && goal > 30 && slowSeconds < 3 ? Math.min(960, width) : 640;
                  bg.post(
                      () -> {
                        if (e != epoch || c != cam || !holder.getSurface().isValid()) return;
                        release();
                        frame = seen = 0;
                        open(holder, e, next, 30, false);
                      });
                  return;
                }
              }
              if (group != null && !announced && (ai == null || ai.started() || ai.failed)) {
                announced = true;
                if (ai != null && ai.failed) {
                  ui.post(
                      () -> {
                        if (epoch == e) home("AI unavailable. Try a badge room.");
                      });
                } else if (link != null) {
                  if (group.teamAI()) {
                    byte[] sample = ai.captured();
                    if (sample != null) link.scan(sample);
                    else announced = false;
                  } else link.send(Squad.READY);
                }
              }
              if (group != null && group.target == Squad.BADGE) {
                if (t - lastScan >= 75) {
                  lastScan = t;
                  int id = Tag.identify(data, w, h, rotation);
                  badgeSample = group.enemy(group.self, id) ? (t << 4) | (id + 1) : 0;
                }
              } else if (group != null && group.target == Squad.COLOR)
                seen = Tag.color(data, w, h, opponent) ? t : 0;
              else if (ai != null) ai.submit(data, w, h, rotation, t, reducedAI, board);
              else if (duel)
                seen =
                    (range
                            ? (Tag.color(data, w, h, 0) || Tag.color(data, w, h, 1))
                            : shirt
                                ? Tag.color(data, w, h, opponent)
                                : Tag.find(data, w, h, opponent, rotation))
                        ? t
                        : 0;
              frame = t;
              c.addCallbackBuffer(data);
            }
          });
      for (int i = 0; i < 3; i++) cam.addCallbackBuffer(new byte[w * h * 3 / 2]);
      cam.startPreview();
    } catch (Exception ex) {
      release();
      if (e == epoch && holder.getSurface().isValid() && !safe) {
        if (goal > 30) open(holder, e, Math.min(width, 960), 30, false);
        else open(holder, e, 640, 30, true);
        return;
      }
      ui.post(
          () -> {
            if (e == epoch) home("Rear camera unavailable. Close other camera apps and retry.");
          });
    }
  }

  void release() {
    Detector old = detector;
    detector = null;
    if (old != null) old.close();
    if (cam != null) {
      cam.setPreviewCallbackWithBuffer(null);
      cam.release();
      cam = null;
    }
  }

  void stopGame() {
    epoch++;
    pendingDuelAddress = null;
    pendingPlay = false;
    practice = null;
    Squad oldSquad = squad;
    squad = null;
    board = null;
    if (oldSquad != null) oldSquad.close();
    playing = false;
    sensors.unregisterListener(this);
    if (bg != null) bg.post(() -> release());
    Socket s = socket;
    ServerSocket ss = server;
    socket = null;
    server = null;
    if (s != null || ss != null)
      tx.execute(
          () -> {
            try {
              if (s != null) s.close();
              if (ss != null) ss.close();
            } catch (Exception ignored) {
            }
          });
  }

  public void onStop() {
    if (mode == 3) {
      resumeRange = true;
      home("");
    } else if ((mode == 1 || mode == 2 || mode == 4) && !playing) {
      int token = ++awayId, e = epoch;
      ui.postDelayed(
          () -> {
            if (e == epoch && token == awayId && away) home("Room closed after 45 seconds away.");
          },
          45000);
    } else if (mode >= 0) home("Session ended while in background.");
    super.onStop();
  }

  public void onDestroy() {
    stopGame();
    pool.release();
    if (music != null) music.release();
    worker.quitSafely();
    tx.shutdown();
    if (tone != null) tone.release();
    super.onDestroy();
  }

  public void onBackPressed() {
    if (mode >= 0 || !mainMenu) home("");
    else super.onBackPressed();
  }

  public void onAccuracyChanged(Sensor s, int n) {}

  public void onSensorChanged(SensorEvent ev) {
    if (hud != null && hud.pause) {
      stamp = 0;
      return;
    }
    if (stamp != 0) {
      float dt = Math.min(.05f, (ev.timestamp - stamp) * 1e-9f);
      int rot = displayRotation;
      float gx = ev.values[0], gy = ev.values[1];
      float turning = rot == 1 ? gx : rot == 3 ? -gx : rot == 2 ? -gy : gy;
      float lifting = rot == 1 ? -gy : rot == 3 ? gy : rot == 2 ? -gx : gx;
      swayX += Math.min(.42f, dt * 12) * (Math.max(-1.8f, Math.min(1.8f, turning)) - swayX);
      swayY += Math.min(.42f, dt * 12) * (Math.max(-1.8f, Math.min(1.8f, lifting)) - swayY);
      if (!gyro) {
        stamp = ev.timestamp;
        return;
      }
      if (practice != null && hud != null) {
        float gain = hud.ads ? .62f : 1f;
        hud.movePractice(hud.tx - turning * dt * .84f * gain, hud.ty - lifting * dt * 1.38f * gain);
        stamp = ev.timestamp;
        return;
      }
      dx += (rot == 1 ? gx : rot == 3 ? -gx : rot == 2 ? -gy : gy) * dt * .84f;
      dy += (rot == 1 ? -gy : rot == 3 ? gy : rot == 2 ? -gx : gx) * dt * 1.38f;
      dx = Math.max(-.6f, Math.min(.6f, dx));
      dy = Math.max(-.58f, Math.min(.58f, dy));
    }
    stamp = ev.timestamp;
  }

  class Hud extends View {
    Paint p = new Paint(3);
    float x, y, r;

    final View world;
    final WeaponView model;

    Hud() {
      super(Arena.this);
      final int session = epoch;
      world =
          new View(Arena.this) {
            protected void onDraw(Canvas canvas) {
              if (session == epoch) drawWorld(canvas);
            }
          };
      model =
          new WeaponView(
              Arena.this,
              game.gun,
              quality,
              () -> {
                if (session == epoch) home("Could not start 3D graphics. Check OpenGL ES support.");
              });
      p.setTextAlign(Paint.Align.CENTER);
      p.setTypeface(Typeface.DEFAULT_BOLD);
    }

    void txt(Canvas c, String t, float a, float b, int size, int color) {
      p.setStyle(Paint.Style.FILL);
      p.setColor(color);
      p.setTextSize(dp(size));
      c.drawText(t, a, b, p);
    }

    void ring(Canvas c, float a, float b, float radius, int col, int thick) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(dp(thick));
      p.setColor(col);
      c.drawCircle(a, b, radius, p);
    }

    boolean pause, held;
    float tx = .5f, ty = .5f;
    long old, burst, lockout;
    float bx, by;
    String reward = "";
    final Path path = new Path();
    final RectF area = new RectF();
    final Rect dst = new Rect();
    final int white = Color.WHITE, navy = 0xff071520, red = 0xffff5035, green = 0xff88ff8e;

    void fill(int col) {
      p.setStyle(Paint.Style.FILL);
      p.setColor(col);
    }

    void box(Canvas c, float l, float t, float r, float b, int col) {
      fill(col);
      c.drawRect(l, t, r, b, p);
    }

    void ball(Canvas c, float x, float y, float r, int col) {
      fill(col);
      c.drawCircle(x, y, r, p);
    }

    void poly(Canvas c, int color, float... v) {
      path.rewind();
      path.moveTo(v[0], v[1]);
      for (int i = 2; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]);
      path.close();
      fill(color);
      c.drawPath(path, p);
    }

    void line(Canvas c, float x, float y, float u, float v, int col, float width) {
      fill(col);
      p.setStrokeWidth(width);
      c.drawLine(x, y, u, v, p);
    }

    boolean ads;
    int finger = -1;
    final Paint imagePaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    final RectF bounds = new RectF();

    void drone(Canvas c, Battle.Bot b, float x, float y, float r) {
      c.save();
      c.rotate((float) Math.sin(b.age * 3 + b.phase) * 6, x, y);
      bounds.set(x - 1.23f * r, y - .82f * r, x + 1.23f * r, y + .82f * r);
      if (droneArt != null) c.drawBitmap(droneArt, null, bounds, imagePaint);

      c.restore();
      if (b.hp < b.max || b.warning > .68f || b.kind == 3) {
        box(c, x - .48f * r, y - .76f * r, x + .48f * r, y - .76f * r + dp(3), 0x99111111);
        box(
            c,
            x - .48f * r,
            y - .76f * r,
            x - .48f * r + .96f * r * b.hp / b.max,
            y - .76f * r + dp(2),
            game.stun > 0 ? ice : b.warning > .68 ? red : lime);
      }
    }

    float focus, lean, clock, shotAge = 1;
    int aimFinger = -1, peek;

    void clearInput() {
      held = false;
      finger = aimFinger = dragFinger = -1;
      peek = 0;
      ads = false;
    }

    float priorReload;

    void weapon(float dt) {
      if (!pause) {
        clock += dt;
        shotAge = shotAge == 0 ? Math.min(.014f, dt) : shotAge + dt;
        focus += Math.max(-dt * 7, Math.min(dt * 7, (ads ? 1 : 0) - focus));
        lean += Math.max(-dt * 6, Math.min(dt * 6, peek - lean));
      }
      float a = focus * focus * (3 - 2 * focus);
      float l = lean * (1.5f - .5f * lean * lean);
      float reload = game.reload > 0 ? 1 - game.reload * 1000 / Battle.load[game.gun] : 0;
      float releaseAt = game.gun == 1 ? .245f : game.gun == 2 ? .318f : .285f;
      if (reload >= releaseAt && priorReload < releaseAt) fx(reloadSound(game.gun));
      if (reload >= .645f && priorReload < .645f) fx(reloadSound(game.gun) + 1);
      if (reload >= .758f && priorReload < .758f) fx(reloadSound(game.gun) + 2);
      priorReload = reload;
      model.pose(
          a,
          l,
          clock,
          Math.min(1, shotAge),
          Math.max(0, reload),
          game.gun == 2
              ? 1.38f
              : game.gun == 1 ? .72f : game.gun == 3 ? .85f : game.gun == 4 ? 1.48f : 1,
          tx - .5f,
          ty - .5f,
          swayX,
          swayY);
    }

    float ox() {
      return practice == null && (gyro || ads) ? dx : 0;
    }

    float oy() {
      return practice == null && (gyro || ads) ? dy : 0;
    }

    final int gold = 0xffffc04d, cyan = 0xff66e5df, coral = 0xffff7162;
    int impactTone = 0xfffff4d4, rangePoints, dummy = 100;
    long noticeAt = -5000, hurtAt = -5000;
    String resultTitle = "", resultDetail = "", hurtText = "";

    void notice(String title, String detail, int tone) {
      resultTitle = title;
      resultDetail = detail;
      impactTone = tone;
      noticeAt = now();
      invalidate();
    }

    int dealtDamage, lostDamage;

    boolean multiplayer() {
      return mode == 1 || mode == 2 || mode == 4;
    }

    void taken(int damage, int hp) {
      hurtAt = now();
      if (multiplayer()) lostDamage = damage;
      else hurtText = "YOU  −" + damage + " HP     /     " + hp + " LEFT";
      invalidate();
    }

    void confirmed(int delta) {
      dealtDamage = delta * 10;
      noticeAt = now();
      fx(5);
      invalidate();
    }

    void panel(Canvas c, float left, float top, float right, float bottom, int color) {
      fill(color);
      c.drawRoundRect(left, top, right, bottom, dp(6), dp(6), p);
    }

    void meter(
        Canvas c, float x, float top, float width, String name, int hp, int max, int accent) {
      float left = x - width / 2;
      panel(c, left, top, left + width, top + dp(39), 0xe60c1419);
      txt(c, name + "   " + hp + " HP", x, top + dp(18), 12, white);
      float unit = (width - dp(16)) / 10f;
      for (int i = 0; i < 10; i++) {
        float start = left + dp(8) + unit * i;
        float frac = Math.min(1f, Math.max(0f, 10f * hp / max - i));
        box(c, start, top + dp(26), start + unit - dp(1), top + dp(31), 0xff41494e);
        if (frac > 0)
          box(c, start, top + dp(26), start + (unit - dp(1)) * frac, top + dp(31), accent);
      }
    }

    void damageNumber(Canvas c, int amount, float x, float y, long age, int color) {
      if (amount <= 0 || age < 0 || age >= 750) return;
      int alpha = Math.min(255, (int) ((750 - age) * 255 / 240));
      y -= dp(22) * age / 750f;
      String label = "−" + amount;
      p.setTextSize(dp(18));
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(dp(2));
      p.setColor((alpha * 4 / 5) << 24);
      c.drawText(label, x, y, p);
      txt(c, label, x, y, 18, (alpha << 24) | (color & 0xffffff));
    }

    void feedback(Canvas c, float w, float h, long t) {
      float u = w / 2;
      if (multiplayer()) {
        damageNumber(c, dealtDamage, u + dp(31), h * .5f - dp(13), t - noticeAt, white);
        damageNumber(c, lostDamage, u, h * .72f, t - hurtAt, coral);
        return;
      }
      long age = t - noticeAt;
      if (age >= 0 && age < 1350) {
        float f = Math.min(1, (1350 - age) / 235f);
        float y = dp(54) + Math.max(0, 1 - age / 110f) * dp(5);
        int a = (int) (255 * f) << 24, accent = a | (impactTone & 0xffffff);
        panel(c, u - dp(106), y, u + dp(106), y + dp(49), ((int) (225 * f) << 24) | 0x0b1217);
        box(c, u - dp(103), y + dp(7), u - dp(100), y + dp(42), accent);
        txt(c, resultTitle, u, y + dp(20), 16, accent);
        txt(c, resultDetail, u, y + dp(39), 12, a | 0xf6f7f6);
      }
      long elapsed = t - hurtAt;
      if (elapsed >= 0 && elapsed < 1250) {
        int edge = ((int) (205 * Math.max(0f, 1 - elapsed / 540f)) << 24) | 0xff4032;
        box(c, 0, 0, w, dp(4), edge);
        box(c, 0, 0, dp(4), h, edge);
        box(c, w - dp(4), 0, w, h, edge);
        float y = h - dp(85);
        panel(c, u - dp(109), y, u + dp(109), y + dp(29), 0xea49181b);
        txt(c, hurtText, u, y + dp(19), 13, 0xffffc4bc);
      }
    }

    float impactX, impactY;

    void markHit(long time) {
      hit = time;
      impactX = mode == 0 ? tx : .5f;
      impactY = mode == 0 ? ty : .5f;
    }

    boolean showBoard;

    int zone(long t) {
      if (mode == 4) {
        Squad.State g = board;
        if (g == null || g.phase != Squad.LIVE) return 0;
        if (g.teamAI()) {
          Detector ai = detector;
          int code = ai == null || t - frame >= 210 ? 0 : ai.target(t);
          return code >= 32 ? code : 0;
        }
        if (g.target == Squad.BADGE) {
          long b = badgeSample;
          return b > 0 && t - (b >>> 4) < 175 ? (int) (b & 15) : 0;
        }
      }
      Detector d = detector;
      if (usingAI()) return d != null && t - frame < 210 ? d.zone(t) : 0;
      long sample = frame;
      return sample != 0 && seen == sample && t - sample < 110 ? 1 : 0;
    }

    boolean locked() {
      return zone(now()) != 0;
    }

    void fire(long t) {
      if (practice != null) {
        if (pause
            || !playing
            || (practiceCamera && (frame == 0 || t - frame > 950))
            || getWidth() == 0) return;
        int pts = practice.shoot(game, tx - ox(), ty - oy(), getHeight() / (float) getWidth());
        if (pts == -2) return;
        flash = t;
        shotAge = 0;
        fx(report(game.gun));
        if (pts > 0) {
          markHit(t);
          fx(5);
          burst = t;
          bx = tx;
          by = ty;
          reward = pts == 10 ? "BULL  +10" : "+" + pts;
        }
        return;
      }
      if (showBoard || (mode == 4 && (board == null || board.phase != Squad.LIVE))) return;
      if (mode != 0) {
        if (frame == 0 || t - last < (mode == 3 ? Battle.delay[gun] : 400) || t - frame > 800)
          return;
        if (game.reload > 0 || game.ammo <= 0) return;
        game.ammo--;
        if (game.ammo == 0) {
          game.reload();
        }
        last = flash = t;
        shotAge = 0;
        shots++;
        fx(report(game.gun));
        int tag = zone(t);
        if (tag != 0) {

          if (mode == 4)
            squad.send(
                board.teamAI() ? tag : board.target == Squad.BADGE ? tag - 1 : tag == 2 ? 9 : 8);
          else if (mode == 3) {
            me++;
            markHit(t);
            fx(5);
            rangePoints += tag;
            if (dummy == 0) dummy = 100;
            int loss = Math.min(dummy, tag * 10);
            dummy -= loss;
            notice(
                (aiPractice ? (tag == 2 ? "HEADSHOT" : "BODY HIT") : "HIT")
                    + "   +"
                    + tag
                    + (tag == 1 ? " PT" : " PTS"),
                "−" + loss + " HP    /    TARGET " + dummy + " HP",
                tag == 2 ? gold : cyan);
          } else if (mode == 1) point(true, tag);
          else send(tag == 2 ? 201 : 200);
        }
        return;
      }
      int n = game.fire(tx - ox(), ty - oy(), getHeight() / (float) getWidth());
      if (n == -2) return;
      flash = t;
      shotAge = 0;
      fx(report(game.gun));
      if (n >= 0) {
        markHit(t);
        notice(
            n > 0 ? "DESTROYED   +" + n + " PTS" : "DRONE HIT",
            "−" + game.dealt + " HP    /    DRONE " + game.remaining + " HP",
            n > 0 ? gold : cyan);
      }
      if (n > 0) {
        fx(3);

        credits += 10;
        prefs
            .edit()
            .putInt("credits", credits)
            .putInt("total", prefs.getInt("total", 0) + 1)
            .apply();
      }
    }

    void key(Canvas c, float x, float y, float r, String name, boolean active) {
      drawControl(c, p, x, y, r, name, active);
    }

    void control(Canvas c, String name, float x, float y, float width) {
      boolean reload = name.equals("RELOAD");
      boolean icon = name.equals("Ⅱ") || name.equals("×");
      float half = icon ? dp(17) : width * .5f;
      panel(c, x - half, y - dp(15), x + half, y + dp(15), faded(0xc60d151c));
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(Math.max(1, dp(1)));
      p.setColor(faded(0x61d7e3e9));
      c.drawRoundRect(x - half, y - dp(15), x + half, y + dp(15), dp(6), dp(6), p);
      if (reload) {
        float cx = x - dp(30);
        p.setColor(faded(lime));
        p.setStrokeWidth(dp(2));
        c.drawArc(cx - dp(6), y - dp(6), cx + dp(6), y + dp(6), 0, 295, false, p);
        c.drawLine(cx + dp(4), y - dp(5), cx + dp(4), y - dp(10), p);
        c.drawLine(cx + dp(4), y - dp(5), cx - dp(1), y - dp(5), p);
        x += dp(9);
      }
      txt(c, name, x, y + dp(icon ? 6 : 4), icon ? 18 : 11, faded(white));
    }

    void small(Canvas c, String name, float x, float y, float width) {
      p.setTextSize(dp(11));
      float half = Math.min(width, p.measureText(name) + dp(24)) * .5f;
      panel(c, x - half, y - dp(13), x + half, y + dp(13), 0xc60d151c);
      txt(c, name, x, y + dp(4), 11, white);
    }

    void drawWorld(Canvas c) {
      float w = getWidth(), h = getHeight(), u = w / 2, v = h / 2;
      boolean solo = mode == 0, live = !solo || cameraView();
      if (!live && scene != null) {
        float z = Math.max(w / scene.getWidth(), h / scene.getHeight());
        float ww = z * scene.getWidth(), hh = z * scene.getHeight();
        bounds.set(u - ww / 2, v - hh / 2, u + ww / 2, v + hh / 2);
        c.drawBitmap(scene, null, bounds, imagePaint);
      }
      if (practice != null) {
        for (int i = 0; i < practice.count; i++) {
          float xx = (practice.x[i] + ox()) * w,
              yy = (practice.y[i] + oy()) * h,
              r = practice.radius[i] * h;
          if (xx < 0 || xx > w || yy < 0 || yy > h) {
            ball(
                c,
                Math.max(dp(12), Math.min(w - dp(12), xx)),
                Math.max(dp(46), Math.min(h - dp(48), yy)),
                dp(5),
                lime);
            continue;
          }
          if (!live) {
            box(c, xx - r * .07f, yy, xx + r * .07f, yy + r * 1.62f, 0xff332c23);
            box(c, xx - r * .55f, yy + r * 1.58f, xx + r * .55f, yy + r * 1.67f, 0xff292721);
          }
          ball(c, xx + r * .04f, yy + r * .07f, r * 1.05f, 0x8f171311);
          ball(c, xx, yy, r * 1.05f, 0xff252422);
          ball(c, xx, yy, r, practice.lit[i] > 0 ? green : 0xfff1e6c9);
          ring(c, xx, yy, r * .80f, 0xff5e5645, 1);
          ball(c, xx, yy, r * .6f, 0xff252a2c);
          ring(c, xx, yy, r * .43f, 0xffb5ac94, 1);
          ball(c, xx, yy, r * .27f, 0xffe54a24);
          ball(c, xx, yy, r * .07f, 0xffffdc8c);
        }
        return;
      }
      if (solo) {
        if (game.stun > 0) c.drawColor(0x353b8d95);
        if (game.pain > 0) c.drawColor(0x43b62d18);
        for (Battle.Bot b : game.bots)
          if (b.alive()) {
            float xx = (b.x + ox()) * w, yy = (b.y + oy()) * h;
            drone(c, b, xx, yy, b.r * w);
            if (xx < 0 || xx > w || yy < 0 || yy > h)
              ball(
                  c,
                  Math.max(dp(14), Math.min(w - dp(14), xx)),
                  Math.max(dp(52), Math.min(h - dp(50), yy)),
                  dp(5),
                  red);
          }
      }
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), u = w / 2, v = h / 2;
      long t = now();
      float elapsed = old == 0 ? 0 : (t - old) * .001f;
      float dt = old == 0 ? 0 : Math.min(.05f, (t - old) * .001f);
      old = t;
      boolean solo = mode == 0, range = mode == 3, live = !solo || cameraView();
      boolean ready = !live || (frame > 0 && t - frame < 950);
      if (playing && !pause && ready) {
        if (practice != null) {
          practice.tick(elapsed, game);
          if (practice.expired) {
            playing = false;
            int e = epoch;
            ui.post(
                () -> {
                  if (e == epoch && practice != null) {
                    playing = true;
                    practiceResults();
                  }
                });
            return;
          }
        } else if (solo) {
          int hp = game.health;
          game.tick(dt);
          if (game.health < hp) {
            fx(7);

            taken(hp - game.health, game.health);
          }
          if (game.win || game.lost) {
            results();
            return;
          }
        } else if (game.reload > 0) {
          game.reload -= dt;
          if (game.reload <= 0) game.ammo = Battle.mag[game.gun];
        }
        if (held && game.gun < 3) fire(t);
      }
      if (solo && !pause) world.invalidate();
      weapon(dt);

      float x = tx * w, y = ty * h;
      int col = !solo && locked() ? green : white;
      if (focus > .91f && game.reload <= 0) {
        ball(c, x, y, dp(4), (optic & 0xffffff) | 0x78000000);
        ball(c, x, y, dp(2), optic);
      } else {
        float gap = dp(5) + Math.max(0, 1 - (t - flash) / 150f) * dp(5);
        for (int i = 0; i < 4; i++) {
          c.save();
          c.rotate(90 * i, x, y);
          line(c, x + gap, y, x + gap + dp(8), y, 0x99131311, dp(3));
          line(c, x + gap, y, x + gap + dp(8), y, col, dp(1));
          c.restore();
        }
        ball(c, x, y, dp(1), col);
      }
      if (!multiplayer() && hit > 0 && t - hit < 310) {
        float f = (t - hit) / 310f, hx = impactX * w, hy = impactY * h;
        int alpha = (int) (255 * (1 - f * f));
        float inner = dp(4) + dp(4) * f, outer = inner + dp(5);
        c.save();
        c.translate(hx, hy);
        for (int i = 0; i < 4; i++) {
          line(c, inner, inner, outer, outer, (alpha / 2 << 24) | 0x100e09, dp(3));
          line(
              c,
              inner,
              inner,
              outer,
              outer,
              (alpha << 24) | (impactTone & 0xffffff),
              Math.max(1, dp(2)));
          c.rotate(90);
        }
        c.restore();
      }
      if (burst > 0 && t - burst < 520)
        txt(c, reward, bx * w, by * h - dp(17) - (t - burst) * .06f, 19, lime);
      float top = dp(28), bottom = h - dp(30);
      control(c, solo ? "Ⅱ" : "×", dp(35), top, dp(41));
      String title =
          solo
              ? "WAVE  " + game.wave + (infinite ? "" : " / 3") + "     " + game.score + " PTS"
              : range
                  ? (aiPractice ? "AI    " : "RANGE    ") + me + " / " + shots
                  : "YOU   " + me + "   :   " + them + "   RIVAL";
      Squad.State g = mode == 4 ? board : null;
      if (g != null)
        title =
            g.teamAI() && g.phase == Squad.WARM
                ? "SCANNED   " + g.readyCount() + " / " + g.count()
                : g.scoreLine();
      if (practice != null)
        title =
            (practice.drill == 2
                    ? ((int) Math.ceil(60 - practice.seconds)) + "s"
                    : practice.drill == 1 ? "TRACK" : "PRECISION")
                + "   "
                + practice.score
                + " PTS";
      boolean match = multiplayer() && (g == null || g.phase != Squad.WARM);
      if (match) {
        panel(c, u - dp(21), dp(10), u + dp(21), dp(42), 0x96111619);
        for (int i = 0; i < 3; i++) {
          float barX = u + dp(7) * (i - 1);
          box(c, barX - dp(2), dp(26 - i * 4), barX + dp(2), dp(34), white);
        }
      } else if (range) {
        meter(c, u - dp(65), dp(8), dp(125), "TARGET", dummy, 100, coral);
        panel(c, u + dp(1), dp(8), u + dp(126), dp(47), 0xe60c1419);
        txt(c, rangePoints + " PTS", u + dp(63), dp(24), 14, gold);
        txt(c, me + " / " + shots + " HITS", u + dp(63), dp(40), 11, white);
      } else small(c, title, u, top, dp(180));
      small(
          c,
          (live ? "CAM " + (t - frame < 1050 ? fps : 0) + "   " : "") + "3D " + model.presentedFps,
          w - dp(83),
          top,
          dp(152));
      if (!ready || (!match && t - noticeAt >= 1350)) {
        if (!ready) small(c, "Starting rear camera…", u, v - dp(46), dp(191));
        else if (!solo) {
          String hint =
              locked()
                  ? "LOCKED"
                  : range
                      ? "Aim at red or blue"
                      : "Target  "
                          + (shirt ? (mode == 1 ? "BLUE" : "RED") : (mode == 1 ? "B" : "A"));
          if (usingAI()) {
            Detector d = detector;
            int z = zone(t);
            hint =
                z == 2 ? "HEAD LOCK" : z == 1 ? "BODY LOCK" : d == null ? "Starting AI…" : d.hint();
          }
          if (g != null) {
            if (g.teamAI()) {
              Detector ai = detector;
              if (g.phase == Squad.WARM) {
                int partner = g.partner();
                boolean done = g.ready[g.self];
                hint =
                    done
                        ? "Waiting for other pairs"
                        : ai == null || !ai.started() ? "Loading AI…" : ai.progress(t);
                small(
                    c,
                    done
                        ? "YOU   #" + (g.self + 1) + "    /    " + g.team(g.self)
                        : "SCAN   #"
                            + (partner + 1)
                            + "   "
                            + g.names[partner]
                            + "   /   "
                            + g.team(partner),
                    u,
                    dp(109),
                    Math.min(w * .75f, dp(345)));
              } else {
                int code = ai == null ? 0 : ai.target(t);
                hint =
                    code == 1
                        ? "TEAMMATE"
                        : code >= 32
                            ? ((code & 1) == 1 ? "HEAD LOCK" : "BODY LOCK")
                            : ai != null && ai.zone(t) != 0
                                ? "Unclear • no tag"
                                : "Center one rival";
              }
            } else if (g.phase == Squad.WARM) hint = "Waiting for cameras…";
            else if (g.target == Squad.BADGE)
              hint = locked() ? "TAG  #" + zone(t) : "Your badge  #" + (g.self + 1);
            else if (g.target == Squad.COLOR)
              hint = locked() ? "LOCKED" : "You are " + g.team(g.self);
          }
          if (g != null || !ads || locked() || usingAI())
            small(c, hint, u, dp(68), dp(g != null && g.teamAI() ? 216 : 155));
        } else if (practice != null)
          small(
              c,
              practice.hits + " / " + practice.shots + "    •    " + practice.accuracy() + "%",
              u,
              dp(56),
              dp(150));
        else if (game.banner > 0)
          small(
              c,
              game.wave % 3 == 0 ? "BOSS INBOUND" : Battle.sectors[game.level].toUpperCase(),
              u,
              dp(69),
              dp(174));
      }
      if (range) {
        control(c, "1v1 DUEL", dp(60), bottom, dp(95));
        control(c, "DRONES", dp(163), bottom, dp(96));
      } else if (practice != null) {
        control(c, "FINISH", dp(48), bottom, dp(79));
        control(c, "RESET", dp(134), bottom, dp(79));
      } else if (solo) {
        small(c, game.health + " HP", dp(56), bottom, dp(82));
        control(
            c, game.emp > 0 ? "EMP  " + (int) Math.ceil(game.emp) : "EMP", dp(144), bottom, dp(80));
      }
      float rad = Math.min(dp(34), h * .098f);
      key(
          c,
          w * .902f,
          h * .704f,
          rad * 1.12f,
          g != null && g.teamAI() && g.phase == Squad.WARM
              ? (g.ready[g.self] ? "READY" : "SCAN")
              : "FIRE",
          held);
      key(c, w * .098f, h * .65f, rad * .86f, "AIM", ads);
      key(c, w * .065f, h * .405f, rad * .66f, "L", peek == -1);
      key(c, w * .155f, h * .405f, rad * .66f, "R", peek == 1);
      control(
          c,
          game.reload > 0
              ? "RELOADING"
              : Battle.guns[game.gun].toUpperCase()
                  + "   "
                  + game.ammo
                  + " / "
                  + Battle.mag[game.gun],
          u,
          bottom,
          dp(158));
      if (game.reload > 0)
        box(
            c,
            u - dp(79),
            bottom + dp(12),
            u - dp(79) + dp(158) * (1 - game.reload * 1000 / Battle.load[game.gun]),
            bottom + dp(15),
            faded(lime));
      control(c, "RELOAD", w - dp(67), bottom, dp(99));
      feedback(c, w, h, t);
      if (pause) {
        c.drawColor(0xdf101312);
        txt(c, "PAUSED", u, h * .29f, 28, white);
        txt(c, "RESUME", u, h * .50f, 20, lime);
        txt(c, "EXIT TO HANGAR", u, h * .72f, 17, white);
      }
      if (showBoard && multiplayer()) {
        c.drawColor(0xe6101314);
        if (g == null) {
          txt(c, "1v1 DUEL", u, h * .35f, 19, lime);
          txt(c, "YOU   " + me + "   :   " + them + "   RIVAL", u, h * .52f, 23, white);
        } else {
          txt(c, g.title() + "    /    FIRST TO " + g.goal(), u, h * .12f, 19, lime);
          int j = 0;
          for (String line : g.roster().split("\n"))
            txt(c, line, u, h * (.22f + .082f * j++), 15, white);
        }
        txt(c, "TAP TO RETURN", u, h * .94f, 14, lime);
      }
      if ((playing || t - noticeAt < 1350 || t - hurtAt < 1250) && !pause) {
        if (model.limit == 30) postInvalidateDelayed(30);
        else postInvalidateOnAnimation();
      }
    }

    int dragFinger = -1;
    float dragX, dragY, fireX, fireY;

    void movePractice(float x, float y) {
      tx = Math.max(.12f, Math.min(.88f, x));
      ty = Math.max(.15f, Math.min(.83f, y));
      invalidate();
    }

    void dragPractice(MotionEvent event) {
      int i = event.findPointerIndex(dragFinger);
      if (i < 0 && held) i = event.findPointerIndex(finger);
      if (i < 0) return;
      boolean firing = event.getPointerId(i) == finger;
      float x = event.getX(i), y = event.getY(i);
      float speed = ads ? .62f : 1f;
      movePractice(
          tx + speed * (x - (firing ? fireX : dragX)) / getWidth(),
          ty + speed * (y - (firing ? fireY : dragY)) / getHeight());
      if (!firing) {
        dragX = x;
        dragY = y;
      }
      // Keep the second finger anchored while the first controls aim.
      int j = event.findPointerIndex(finger);
      if (j >= 0) {
        fireX = event.getX(j);
        fireY = event.getY(j);
      }
    }

    void practiceDown(int id, float a, float b, float w, float h) {
      if (Math.hypot(a - w * .902f, b - h * .704f) < Math.min(dp(52), h * .145f)) {
        if (held) return;
        finger = id;
        held = true;
        fireX = a;
        fireY = b;
        fire(now());
        return;
      }
      if (dragFinger != -1) return;
      dragFinger = id;
      dragX = a;
      dragY = b;
      if (!gyro && !held) {
        for (int i = 0; i < practice.count; i++) {
          if (Math.hypot(a - practice.x[i] * w, b - practice.y[i] * h) <= practice.radius[i] * h) {
            movePractice(a / w, b / h);
            fire(now());
            break;
          }
        }
      }
    }

    public boolean onTouchEvent(MotionEvent ev) {
      int action = ev.getActionMasked(), index = ev.getActionIndex(), id = ev.getPointerId(index);
      float a = ev.getX(index), b = ev.getY(index), w = getWidth(), h = getHeight();
      if (!playing) return true;
      if (action == MotionEvent.ACTION_CANCEL) {
        clearInput();
        invalidate();
        return true;
      }
      if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
        if (id == dragFinger || action == MotionEvent.ACTION_UP) dragFinger = -1;
        if (id == aimFinger || action == MotionEvent.ACTION_UP) {
          aimFinger = -1;
          if (holdAim) ads = false;
        }
        if (id == finger || action == MotionEvent.ACTION_UP) {
          held = false;
          finger = -1;
        }
        invalidate();
        return true;
      }
      if (action == MotionEvent.ACTION_MOVE && practice != null) {
        if (!pause) dragPractice(ev);
        return true;
      }
      if (action == MotionEvent.ACTION_MOVE && held && !gyro && ads && mode == 0) {
        int i = ev.findPointerIndex(finger);
        if (i >= 0 && ev.getX(i) < w * .83f) {
          dx = .5f - ev.getX(i) / w;
          dy = .5f - ev.getY(i) / h;
        }
        return true;
      }
      if (action == MotionEvent.ACTION_MOVE && held && !gyro && !ads && mode == 0) {
        int i = ev.findPointerIndex(finger);
        if (i >= 0 && ev.getY(i) < h - dp(55) && ev.getX(i) < w * .83f) {
          tx = ev.getX(i) / w;
          ty = ev.getY(i) / h;
        }
        return true;
      }
      if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_POINTER_DOWN)
        return true;
      if (pause) {
        if (Math.abs(b / h - .72f) < .085f) home("");
        else if (Math.abs(b / h - .50f) < .09f) {
          pause = false;
          old = 0;
          invalidate();
        }
        return true;
      }
      if (multiplayer() && (showBoard || (b < dp(54) && Math.abs(a - w / 2) < dp(40)))) {
        clearInput();
        showBoard = !showBoard;
        invalidate();
        return true;
      }
      if (b < dp(54) && a < dp(66)) {
        if (mode != 0) home("");
        else {
          pause = true;
          clearInput();
          invalidate();
        }
        return true;
      }
      if (mode == 4 && board != null && board.teamAI() && board.phase == Squad.WARM) {
        Detector ai = detector;
        if (!board.ready[board.self]
            && ai != null
            && Math.hypot(a - w * .902f, b - h * .704f) < dp(53)) ai.scan(now());
        return true;
      }
      if (Math.abs(b - h * .405f) < Math.min(dp(31), h * .095f) && a < w * .205f) {
        int side = a < w * .11f ? -1 : 1;
        peek = peek == side ? 0 : side;
        invalidate();
        return true;
      }
      if (Math.hypot(a - w * .098f, b - h * .65f) < Math.min(dp(47), h * .14f)) {
        if (holdAim) {
          ads = true;
          aimFinger = id;
        } else ads = !ads;
        if (!gyro) {
          dx = dy = 0;
        }
        if (practice == null) tx = ty = .5f;
        invalidate();
        return true;
      }
      if (b > h - dp(53)
          && !(practice != null
              && Math.hypot(a - w * .902f, b - h * .704f) < Math.min(dp(52), h * .145f))) {
        if (mode == 3 && a < dp(215)) {
          held = false;
          stopGame();
          mode = -1;
          if (a < dp(112)) duel();
          else {
            ar = true;
            infinite = false;
            startSolo();
          }
          return true;
        }
        if (practice != null && a < dp(175)) {
          clearInput();
          if (a < dp(90)) practiceResults();
          else {
            practice = new Practice(drill, now());
            game.ammo = Battle.mag[game.gun];
            game.ready = game.reload = 0;
            burst = hit = flash = 0;
            tx = ty = .5f;
            dx = dy = 0;
            old = 0;
            invalidate();
          }
          return true;
        }
        if (mode == 0 && a < dp(188)) {
          if (game.shock()) fx(4);
          return true;
        }
        if (a > w - dp(127) || Math.abs(a - w / 2) < dp(82)) {
          if (game.reload <= 0 && game.ammo < Battle.mag[game.gun]) {
            game.reload();
          }
          return true;
        }
      }
      if (practice != null) {
        practiceDown(id, a, b, w, h);
        return true;
      }
      if (held) return true;
      if (mode == 0 && !gyro && ads && a < w * .83f) {
        dx = .5f - a / w;
        dy = .5f - b / h;
      }
      if (mode == 0 && !gyro && !ads && a < w * .83f) {
        tx = a / w;
        ty = b / h;
      } else if (gyro || ads || mode != 0) {
        tx = ty = .5f;
      }
      held = true;
      finger = id;
      fire(now());
      return true;
    }
  }
}
