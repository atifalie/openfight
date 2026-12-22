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
  final int lime = 0xffffa332, ink = 0xff09121c, ice = 0xff62e4ff;
  Handler ui = new Handler(Looper.getMainLooper());
  ExecutorService tx = Executors.newSingleThreadExecutor();
  SensorManager sensors;
  ToneGenerator tone;
  SharedPreferences prefs;
  volatile int epoch;
  volatile Socket socket;
  volatile ServerSocket server;
  volatile long seen, frame;
  volatile int fps;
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
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(58));
    p.topMargin = dp(12);
    v.setLayoutParams(p);
    v.setOnClickListener(x -> action.run());
  }

  Bitmap cover, scene;
  int credits, power, shield;
  int stage, gun, unlocked;
  boolean infinite, ar, aim, sound, musicOn, shirt;
  Battle game;
  SoundPool pool;
  int[] sounds = new int[8];
  MediaPlayer music;

  Bitmap read(String s) {
    try (InputStream f = getAssets().open(s)) {
      return BitmapFactory.decodeStream(f);
    } catch (Exception e) {
      return null;
    }
  }

  void setup() {
    credits = prefs.getInt("credits", 0);
    power = prefs.getInt("power", 0);
    shield = prefs.getInt("shield", 0);
    cover = read("title.png");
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
      for (int i = 0; i < 8; i++)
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
    if (sound) pool.play(sounds[n], .77f, .77f, 1, 0, 1);
  }

  boolean resumeRange;

  public void onResume() {
    super.onResume();
    if (resumeRange) {
      resumeRange = false;
      if (checkSelfPermission("android.permission.CAMERA") == 0) launch(3);
    }
    if (music != null && musicOn) music.start();
  }

  public void onPause() {
    if (music != null) music.pause();
    if (mode == 0 && hud != null) {
      hud.held = false;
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
    art.setImageBitmap(hero ? cover : scene);
    art.setAlpha(hero ? 1f : .18f);
    layer.addView(art);
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    layer.addView(scroll);
    menu = new LinearLayout(this);
    menu.setOrientation(1);
    menu.setGravity(16);
    menu.setPadding(dp(23), dp(30), dp(23), dp(32));
    scroll.addView(menu);
    setContentView(layer);
  }

  void home(String msg) {
    stopGame();
    mode = -1;
    page(true);
    TextView brand = label("OPENFIGHT", 43, Color.WHITE);
    brand.setTypeface(Typeface.create("sans-serif-black", 3));
    brand.setGravity(17);
    brand.setShadowLayer(9, 0, 3, ink);
    View space = new View(this);
    menu.addView(space, new LinearLayout.LayoutParams(-1, dp(130), 1));
    if (!msg.isEmpty()) {
      TextView m = label(msg, 16, Color.WHITE);
      m.setBackgroundColor(0xdc081624);
    }
    label(
            "SECTOR  0"
                + (unlocked + 1)
                + "     /     "
                + Battle.guns[gun].toUpperCase()
                + "     /     "
                + prefs.getInt("total", 0)
                + " KILLS",
            13,
            ice)
        .setShadowLayer(6, 0, 1, ink);
    button("OPEN CAMERA", lime, () -> request(3));
    button("CAMERA DUEL   /   1v1", 0xe51a3545, this::duel);
    button("CAMPAIGN", 0xe51a3545, () -> missions(false));
    button("SURVIVAL", 0xe51a3545, () -> missions(true));

    button("ARMORY   /   SETTINGS", 0xe51a3545, this::settings);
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
            k == stage ? lime : 0xee203747,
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
        ar ? "VIEW   /   LIVE CAMERA" : "VIEW   /   ORBITAL YARD",
        0xff193849,
        () -> {
          ar = !ar;

          missions(infinite);
        });
    button("DEPLOY   •   " + Battle.guns[gun], lime, this::startSolo);
    button("BACK", 0xff193849, () -> home(""));
  }

  void startSolo() {
    if (ar) request(0);
    else launch(0);
  }

  void settings() {
    page(false);
    label("ARMORY", 32, Color.WHITE);
    String[] desc = {
      "Balanced   /   18 rounds", "Rapid fire   /   36 rounds", "Heavy shot   /   6 rounds"
    };
    for (int i = 0; i < 3; i++) {
      final int k = i;
      button(
          Battle.guns[k] + "    " + desc[k],
          gun == k ? lime : 0xff193849,
          () -> {
            gun = k;
            prefs.edit().putInt("gun", gun).apply();
            fx(k);
            settings();
          });
    }
    label("WORKSHOP    /    " + credits + " CR", 16, lime);
    button(
        "Damage +"
            + power
            + "    /    "
            + (power >= 3 ? "MAX" : "Upgrade  " + ((power + 1) * 100) + " CR"),
        0xff193849,
        () -> upgrade(true));
    button(
        "Armor +"
            + (shield * 10)
            + "    /    "
            + (shield >= 3 ? "MAX" : "Upgrade  " + ((shield + 1) * 75) + " CR"),
        0xff193849,
        () -> upgrade(false));
    label("CONTROLS & AUDIO", 16, ice);
    button(
        "AIM    /    " + (aim ? "GYROSCOPE" : "TOUCH"),
        0xff193849,
        () -> {
          aim = !aim;
          prefs.edit().putBoolean("cameraAim", aim).apply();
          settings();
        });
    button(
        "SOUND    /    " + (sound ? "ON" : "OFF"),
        0xff193849,
        () -> {
          sound = !sound;
          prefs.edit().putBoolean("sound", sound).apply();
          fx(5);
          settings();
        });
    button(
        "MUSIC    /    " + (musicOn ? "ON" : "OFF"),
        0xff193849,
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

  void duel() {
    page(false);
    label("WI-FI DUEL", 31, Color.WHITE);
    label(
        "First to 10 tags. Use the same trusted Wi-Fi and select the same target mode on both"
            + " phones. Guest enters the host’s address.",
        16,
        Color.WHITE);
    button(
        shirt ? "TARGET   /   SHIRT COLOR" : "TARGET   /   PRINTED BADGE",
        0xff193849,
        () -> {
          shirt = !shirt;
          duel();
        });
    label(
        shirt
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
    button("HOST   /   " + (shirt ? "RED" : "A"), lime, () -> request(1));
    button("JOIN   /   " + (shirt ? "BLUE" : "B"), 0xff193849, () -> request(2));
    button("BACK", 0xff193849, () -> home(""));
  }

  void results() {
    Battle b = game;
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
          label(b.score + " PTS  /  +" + (b.kills * 10) + " CR", 25, Color.WHITE);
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
          button("REPLAY", 0xff193849, this::startSolo);
          button("HANGAR", 0xff193849, () -> home(""));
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
    if (m == 0 || m == 3) {
      play();
      return;
    }
    menu.removeAllViews();
    label(
        m == 1
            ? (shirt ? "HOST   /   RED" : "HOST   /   A")
            : (shirt ? "JOIN   /   BLUE" : "JOIN   /   B"),
        32,
        lime);
    if (m == 1) {
      String ips = "";
      try {
        for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces()))
          for (InetAddress a : Collections.list(ni.getInetAddresses()))
            if (a instanceof Inet4Address && a.isSiteLocalAddress())
              ips += a.getHostAddress() + "  ";
      } catch (Exception ignored) {
      }
      label("Share your Wi-Fi address", 16, ice);
      label(ips.isEmpty() ? "Check Wi-Fi settings" : ips, 22, Color.WHITE);
      status = label("Waiting for player B…", 17, Color.WHITE);
      connect(null);
    } else {
      label("Enter the host’s Wi-Fi address", 16, ice);
      EditText ip = new EditText(this);
      ip.setHint("192.168.1.5");
      ip.setInputType(3);
      menu.addView(ip);
      status = label("", 16, ice);
      button(
          "CONNECT",
          lime,
          () -> {
            String addr = ip.getText().toString().trim();
            if (!addr.matches("[0-9]{1,3}([.][0-9]{1,3}){3}")) {
              status.setText("Enter an IPv4 address");
              return;
            }
            if (status.getText().equals("Connecting…")) return;
            status.setText("Connecting…");
            connect(addr);
          });
    }
    button("CANCEL", 0xff24364a, () -> home(""));
  }

  void connect(String addr) {
    int e = epoch;
    new Thread(
            () -> {
              try {
                Socket s;
                if (addr == null) {
                  ServerSocket ss = new ServerSocket();
                  ss.setReuseAddress(true);
                  ss.bind(new InetSocketAddress(37829));
                  if (e != epoch) {
                    ss.close();
                    return;
                  }
                  server = ss;
                  s = ss.accept();
                  ss.close();
                } else {
                  InetAddress ip = InetAddress.getByName(addr);
                  if (!ip.isSiteLocalAddress()) throw new IOException();
                  s = new Socket();
                  s.connect(new InetSocketAddress(ip, 37829), 5000);
                }
                if (e != epoch) {
                  s.close();
                  return;
                }
                socket = s;
                s.setTcpNoDelay(true);
                s.setSoTimeout(6000);
                DataInputStream in = new DataInputStream(s.getInputStream());
                DataOutputStream out = new DataOutputStream(s.getOutputStream());
                out.writeInt((shirt ? 0x50544733 : 0x50544732));
                if (in.readInt() != (shirt ? 0x50544733 : 0x50544732)) throw new IOException();
                ui.post(
                    () -> {
                      if (e == epoch) {
                        play();
                        ping(e);
                      }
                    });
                while (e == epoch) {
                  int v = in.readUnsignedByte();
                  if (v == 255) continue;
                  ui.post(
                      () -> {
                        if (e != epoch || !playing) return;
                        if (mode == 1 && v == 200) point(false);
                        else if (mode == 2 && v <= 120) {
                          me = v % 11;
                          them = v / 11;
                          finishRound();
                        }
                      });
                }
              } catch (Exception ex) {
                ui.post(
                    () -> {
                      if (e == epoch && (!playing || Math.max(me, them) < 10))
                        home("Check Wi-Fi and match the target mode on both phones.");
                    });
              }
            })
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
    if (!local && now() - remote < 300) return;
    if (local) me++;
    else {
      them++;
      remote = now();
    }
    send(me * 11 + them);
    finishRound();
  }

  void finishRound() {
    if (Math.max(me, them) >= 10) {
      playing = false;
      int e = epoch;
      ui.postDelayed(
          () -> {
            if (e == epoch) home((me > them ? "Victory" : "Defeat") + "   " + me + " : " + them);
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
    dx = dy = 0;
    game = new Battle(infinite ? 0 : stage, gun, infinite, start);
    game.power = power;
    game.shield = shield;
    game.health += shield * 10;
    root = new FrameLayout(this);
    root.setBackgroundColor(ink);
    SurfaceView surface = new SurfaceView(this);
    if (mode != 0 || ar) root.addView(surface);
    hud = new Hud();
    root.addView(hud);
    setContentView(root);
    Sensor sensor = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
    gyro =
        mode == 0
            && aim
            && sensor != null
            && sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
    if (mode == 0 && !ar) return;
    ui.postDelayed(
        () -> {
          if (epoch == e && playing && frame == 0)
            home("No camera frames. Close other camera apps and tap Open Camera.");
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
        if (size == null || Math.abs(z.width - 1280) < Math.abs(size.width - 1280)) size = z;
      final int w = size.width, h = size.height;
      p.setPreviewSize(w, h);
      p.setPreviewFormat(17);
      if (p.getSupportedFocusModes().contains("continuous-video"))
        p.setFocusMode("continuous-video");
      cam.setParameters(p);
      cam.setDisplayOrientation(info.orientation);
      cam.setPreviewDisplay(holder);
      ui.post(
          () -> {
            if (e != epoch) return;
            float scale = Math.max(root.getWidth() / (float) h, root.getHeight() / (float) w);
            if (info.orientation % 180 == 0) {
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
      final int opponent = mode == 1 ? 1 : 0;
      final boolean duel = mode != 0;
      final boolean range = mode == 3;
      cam.setPreviewCallbackWithBuffer(
          new Camera.PreviewCallback() {
            long then = now();
            int count;

            public void onPreviewFrame(byte[] data, Camera c) {
              if (e != epoch || data == null) return;
              long t = now();
              frame = t;
              count++;
              if (t - then >= 1000) {
                fps = (int) (count * 1000L / (t - then));
                count = 0;
                then = t;
              }
              if (duel)
                seen =
                    (range
                            ? (Tag.color(data, w, h, 0) || Tag.color(data, w, h, 1))
                            : shirt
                                ? Tag.color(data, w, h, opponent)
                                : Tag.find(data, w, h, opponent, info.orientation))
                        ? t
                        : 0;
              c.addCallbackBuffer(data);
            }
          });
      for (int i = 0; i < 2; i++) cam.addCallbackBuffer(new byte[w * h * 3 / 2]);
      cam.startPreview();
    } catch (Exception ex) {
      release();
      ui.post(
          () -> {
            if (e == epoch) home("Rear camera unavailable. Close other camera apps and retry.");
          });
    }
  }

  void release() {
    if (cam != null) {
      cam.setPreviewCallbackWithBuffer(null);
      cam.release();
      cam = null;
    }
  }

  void stopGame() {
    epoch++;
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
      dx += ev.values[1] * dt;
      dy += ev.values[0] * dt * .65f;
      dx = Math.max(-.6f, Math.min(.6f, dx));
      dy = Math.max(-.4f, Math.min(.4f, dy));
    }
    stamp = ev.timestamp;
  }

  class Hud extends View {
    Paint p = new Paint(3);
    float x, y, r;

    Hud() {
      super(Arena.this);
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
    long old, burst, damageAt, lockout;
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

    void drone(Canvas c, Battle.Bot b, float x, float y, float r) {
      c.save();
      c.translate(x, y);
      c.scale(r / 100, r / 100);
      c.rotate((float) Math.sin(b.age * 3 + b.phase) * 8);
      int armor =
          b.flash > 0
              ? white
              : b.kind == 0 ? lime : b.kind == 1 ? ice : b.kind == 2 ? 0xffdadde2 : 0xffe74732;
      for (int side = -1; side <= 1; side += 2) {
        c.save();
        c.scale(side, 1);
        poly(c, navy, 20, -31, 123, -70, 98, 21, 45, 45);
        poly(c, armor, 40, -30, 116, -61, 100, -19, 45, 1);
        ball(c, 76, 0, 31, navy);
        ball(c, 76, 0, 24, 0xff426176);
        c.save();
        c.translate(76, 0);
        c.rotate(b.age * 480);
        for (int k = 0; k < 5; k++) {
          c.rotate(72);
          line(c, 0, 0, 18, 5, navy, 8);
        }
        c.restore();
        ball(c, 76, 0, 7, ice);
        if (b.kind >= 2) {
          poly(c, navy, 44, 15, 110, 33, 77, 68, 43, 56);
          line(c, 54, 34, 86, 43, armor, 9);
        }
        if (b.kind == 3) {
          poly(c, navy, 15, -35, 52, -106, 69, -33);
          poly(c, armor, 30, -47, 49, -86, 54, -41);
        }
        c.restore();
      }
      poly(c, navy, -65, -24, -36, -61, 36, -61, 65, -24, 46, 36, 0, 84, -46, 36);
      poly(c, armor, -58, -26, -31, -54, 31, -54, 58, -26, 39, 26, 0, 74, -39, 26);
      poly(c, 0xff364659, -49, -19, 0, -42, 49, -19, 33, 28, 0, 51, -33, 28);
      ball(c, 0, 0, 35, navy);
      ball(c, 0, 0, 25, game.stun > 0 ? ice : red);
      ball(c, -3, -2, 13, white);
      if (b.warning > .70f && game.stun <= 0) ring(c, 0, 0, 95, red, 6);
      c.restore();
      box(c, x - r * .65f, y - r * 1.03f, x + r * .65f, y - r * .93f, navy);
      box(
          c,
          x - r * .65f,
          y - r * 1.03f,
          x - r * .65f + 1.3f * r * b.hp / b.max,
          y - r * .93f,
          b.warning > .7f ? red : ice);
    }

    void weapon(Canvas c, float w, float h, long t) {
      int k = mode == 0 || mode == 3 ? gun : 0;
      float rec = Math.max(0, 1 - (t - flash) / 130f),
          down =
              game.reload > 0 ? (float) Math.sin(Math.PI * game.reload * 1000 / Battle.load[k]) : 0;
      c.save();
      c.translate(w * .5f, h * .64f + rec * dp(12) + down * h * .19f);
      c.scale(w / 400, w / 400);
      c.rotate(-down * 23);
      int armor = k == 0 ? lime : k == 1 ? ice : 0xffff5944;
      if (rec > .44f) {
        poly(c, 0xcaff9210, -21, 9, -43, -47, -8, -34, 0, -100, 14, -32, 51, -52, 25, 11);
        ball(c, 0, -16, 14, white);
      }
      if (k == 2) {
        box(c, -32, 0, 0, 83, navy);
        box(c, 3, 0, 34, 83, navy);
        box(c, -30, 3, 32, 11, armor);
      } else {
        box(c, -15, 0, 15, 54, navy);
        box(c, -15, 6, 15, 12, armor);
      }
      poly(c, navy, -20, 28, 24, 28, 190, 282, 155, 460, 13, 353, -41, 115);
      poly(c, 0xff5e7681, -12, 33, 15, 33, 109, 175, 14, 196, -31, 105);
      poly(c, 0xff1d3342, -21, 48, 4, 48, 24, 148, -22, 119);
      poly(c, armor, 21, 44, 56, 78, 178, 254, 123, 279, 47, 132);
      poly(c, 0xff304957, -23, 118, 35, 137, 141, 311, 68, 303);
      for (int i = 0; i < 5; i++)
        line(c, 53 + i * 12, 102 + i * 16, 69 + i * 12, 99 + i * 16, navy, 6);
      box(c, -19, 27, 22, 67, navy);
      box(c, -14, 31, 17, 51, 0xff287b89);
      box(c, -10, 37, 13, 44, ice);
      if (k == 1) {
        box(c, -45, 65, -26, 126, navy);
        box(c, -42, 73, -33, 116, armor);
      }
      box(c, -5, 100, 44, 127, navy);
      txt(c, mode == 0 ? "" + game.ammo : "∞", 19, 121, 14, ice);
      c.restore();
    }

    float ox() {
      return gyro ? dx : 0;
    }

    float oy() {
      return gyro ? dy : 0;
    }

    boolean locked() {
      return seen != 0 && now() - seen < 115;
    }

    void fire(long t) {
      if (mode != 0) {
        if (frame == 0 || t - last < (mode == 3 ? Battle.delay[gun] : 400) || t - frame > 800)
          return;
        last = flash = t;
        shots++;
        fx(mode == 3 ? gun : 0);
        if (locked()) {
          hit = t;
          fx(5);
          if (mode == 3) me++;
          else if (mode == 1) point(true);
          else send(200);
        }
        return;
      }
      int n = game.fire(tx - ox(), ty - oy(), getHeight() / (float) getWidth());
      if (n == -2) return;
      flash = t;
      fx(gun);
      if (n >= 0) hit = t;
      if (n > 0) {
        fx(3);
        burst = t;
        bx = tx;
        by = ty;
        reward = "+" + n;
        credits += 10;
        prefs
            .edit()
            .putInt("credits", credits)
            .putInt("total", prefs.getInt("total", 0) + 1)
            .apply();
      }
      if (game.reload > 0) fx(5);
    }

    void control(Canvas c, float x, float y, float r, String s, int color) {
      ball(c, x, y, r, 0xdf071520);
      ring(c, x, y, r, color, 2);
      txt(c, s, x, y + dp(5), 13, color);
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), u = w / 2, v = h / 2;
      long t = now();
      float dt = old == 0 ? 0 : Math.min(.05f, (t - old) * .001f);
      old = t;
      boolean solo = mode == 0;
      if (solo && !ar && scene != null) {
        float z = Math.max(w / scene.getWidth(), h / scene.getHeight());
        int ww = (int) (z * scene.getWidth()), hh = (int) (z * scene.getHeight());
        dst.set((int) (w - ww) / 2, (int) (h - hh) / 2, (int) (w + ww) / 2, (int) (h + hh) / 2);
        c.drawBitmap(scene, null, dst, null);
      }
      if (solo && playing && !pause && (!ar || (frame > 0 && t - frame < 950))) {
        int hp = game.health;
        game.tick(dt);
        if (game.health < hp) {
          fx(7);
          damageAt = t;
        }
        if (game.win || game.lost) {
          results();
          return;
        }
        if (held) fire(t);
      }
      if (solo) {
        if (!ar)
          c.drawColor(new int[] {0, 0x3538160c, 0x46311a64, 0x55a12c05, 0x66061136}[game.level]);
        if (game.stun > 0) c.drawColor(0x5035eaff);
        if (game.pain > 0) c.drawColor(0x50ff3520);
        for (Battle.Bot b : game.bots)
          if (b.alive()) {
            float xx = (b.x + ox()) * w, yy = (b.y + oy()) * h;
            drone(c, b, xx, yy, b.r * w);
            if (xx < 0 || xx > w || yy < 0 || yy > h * .78f)
              ball(
                  c,
                  Math.max(14, Math.min(w - 14, xx)),
                  Math.max(dp(102), Math.min(h * .73f, yy)),
                  dp(6),
                  red);
          }
      }
      if (mode == 3 && held) fire(t);
      weapon(c, w, h, t);
      float x = tx * w, y = ty * h;
      if (t - flash < 94) {
        line(c, u, h * .65f, x, y, 0xb3ff8c25, dp(5));
        line(c, u, h * .65f, x, y, white, dp(2));
      }
      if (t - burst < 480) {
        float f = (t - burst) / 480f;
        for (int j = 0; j < 15; j++) {
          float a = j * 2.4f;
          ball(
              c,
              bx * w + (float) Math.cos(a) * f * dp(78),
              by * h + (float) Math.sin(a) * f * dp(78),
              dp(6) * (1 - f),
              j % 2 == 0 ? lime : white);
        }
        txt(c, reward, bx * w, by * h - f * dp(80), 21, white);
      }
      int col = solo ? (t - hit < 120 ? lime : white) : locked() ? green : white;
      ring(c, x, y, dp(17), navy, 4);
      ring(c, x, y, dp(17), col, 2);
      ball(c, x, y, dp(2), col);
      if (t - hit < 130)
        for (int i = 0; i < 4; i++) {
          c.save();
          c.rotate(90 * i, x, y);
          line(c, x + dp(10), y + dp(10), x + dp(19), y + dp(19), lime, dp(3));
          c.restore();
        }
      if (mode == 3) {
        box(c, 0, 0, w, dp(106), 0xe3071520);
        txt(c, "×", dp(28), dp(45), 24, white);
        txt(c, "LIVE RANGE    " + me + " / " + shots, u, dp(42), 18, white);
        txt(
            c,
            frame == 0 || t - frame > 950
                ? "Starting rear camera…"
                : locked() ? "LOCKED   •   " + fps + " FPS" : "Aim at a red or blue object",
            u,
            dp(71),
            15,
            col);
        txt(c, "Stand still   •   Hold FIRE to shoot", u, dp(92), 13, ice);
        float cy = h - dp(71), rad = Math.min(w * .10f, dp(40));
        box(c, dp(12), cy - dp(29), w * .36f, cy + dp(29), lime);
        txt(c, "1v1 DUEL", w * .18f + dp(6), cy + dp(5), 15, navy);
        box(c, w * .38f, cy - dp(29), w * .66f, cy + dp(29), 0xe6071520);
        txt(c, "DRONES", w * .52f, cy + dp(5), 14, white);
        control(c, w * .84f, cy, rad * 1.2f, "FIRE", lime);
        if (playing) postInvalidateOnAnimation();
        return;
      }
      box(c, 0, 0, w, dp(89), 0xe3071520);
      txt(c, solo ? "Ⅱ" : "×", dp(28), dp(45), 22, white);
      txt(
          c,
          solo
              ? "WAVE " + game.wave + (infinite ? "" : " / 3") + "      " + game.score + " PTS"
              : "YOU  " + me + "    :    " + them + "  RIVAL",
          u,
          dp(38),
          18,
          white);
      if (solo) {
        box(c, w * .12f, dp(57), w * .66f, dp(67), 0xff394553);
        box(
            c,
            w * .12f,
            dp(57),
            w * (.12f + .54f * game.health / (100 + shield * 10)),
            dp(67),
            game.health > 30 ? ice : red);
        txt(c, game.health + " HP", w * .82f, dp(68), 14, white);
        if (game.banner > 0) {
          box(c, 0, h * .32f, w, h * .42f, 0xda081722);
          txt(
              c,
              game.wave % 3 == 0 ? "BOSS INBOUND" : Battle.sectors[game.level].toUpperCase(),
              u,
              h * .38f,
              23,
              lime);
        }
        if (game.combo > 1) txt(c, "×" + Math.min(5, game.combo) + " COMBO", u, dp(115), 17, lime);
      } else
        txt(
            c,
            (locked()
                    ? "LOCKED"
                    : "AIM AT " + (shirt ? (mode == 1 ? "BLUE" : "RED") : (mode == 1 ? "B" : "A")))
                + "   •   "
                + fps
                + " FPS",
            u,
            dp(69),
            15,
            col);
      float rad = Math.min(w * .097f, dp(40));
      float cy = h - dp(71);
      if (solo) {
        control(c, w * .16f, cy, rad, game.emp > 0 ? (int) Math.ceil(game.emp) + "s" : "EMP", ice);
        control(
            c,
            w * .5f,
            cy,
            rad,
            game.reload > 0 ? "LOAD" : game.ammo + "/" + Battle.mag[gun],
            white);
        if (game.reload > 0)
          box(
              c,
              w * .34f,
              h - dp(125),
              w * (.34f + .32f * (1 - game.reload * 1000 / Battle.load[gun])),
              h - dp(120),
              lime);
      }
      control(c, w * .84f, cy, rad * 1.22f, "FIRE", lime);
      if ((!solo || ar) && t - frame > 950) txt(c, "Waiting for camera", u, h * .6f, 17, white);
      if (pause) {
        c.drawColor(0xe5071520);
        txt(c, "PAUSED", u, h * .35f, 30, white);
        txt(c, "RESUME", u, h * .5f, 20, lime);
        txt(c, "EXIT TO HANGAR", u, h * .65f, 18, white);
      }
      if (playing && !pause) postInvalidateOnAnimation();
    }

    public boolean onTouchEvent(MotionEvent ev) {
      int action = ev.getActionMasked();
      float a = ev.getX(), b = ev.getY(), w = getWidth(), h = getHeight();
      if (!playing) return true;
      if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
        held = false;
        return true;
      }
      if (action == MotionEvent.ACTION_MOVE && held && !gyro && mode == 0 && b < h - dp(124)) {
        tx = a / w;
        ty = b / h;
        return true;
      }
      if (action != MotionEvent.ACTION_DOWN) return true;
      if (pause) {
        if (Math.abs(b / h - .65f) < .07f) home("");
        else if (Math.abs(b / h - .5f) < .07f) {
          pause = false;
          old = 0;
          invalidate();
        }
        return true;
      }
      if (b < dp(80) && a < dp(66)) {
        if (mode != 0) home("");
        else {
          pause = true;
          held = false;
          invalidate();
        }
        return true;
      }
      if (mode == 3) {
        if (Math.abs(b - (h - dp(71))) < dp(38) && a < w * .67f) {
          held = false;
          stopGame();
          mode = -1;
          if (a < w * .37f) duel();
          else {
            ar = true;
            infinite = false;
            startSolo();
          }
        } else {
          held = true;
          fire(now());
        }
        return true;
      }
      if (mode != 0) {
        fire(now());
        return true;
      }
      if (b > h - dp(124)) {
        if (a < w * .33f) {
          if (game.shock()) fx(4);
          return true;
        }
        if (a < w * .67f) {
          game.reload();
          if (game.reload > 0) fx(5);
          return true;
        }
      } else if (!gyro) {
        tx = a / w;
        ty = b / h;
      }
      if (gyro) {
        tx = ty = .5f;
      }
      held = true;
      fire(now());
      return true;
    }
  }
}
