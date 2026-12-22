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

  int cap() {
    return Performance.cap(saver || battery.isPowerSaveMode(), thermal);
  }

  void heatCheck(int e) {
    if (e != epoch || !playing) return;
    if (Build.VERSION.SDK_INT >= 29) thermal = battery.getCurrentThermalStatus();
    int rate = cap();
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
  int[] sounds = new int[17];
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
      pool.play(sounds[n], .77f, .77f, 1, 0, n < 3 ? .965f + (float) Math.random() * .07f : 1);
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
      scroll.setBackgroundColor(0xc2101313);
      scroll.setLayoutParams(
          new FrameLayout.LayoutParams(
              Math.min(dp(358), getResources().getDisplayMetrics().widthPixels / 2),
              -1,
              Gravity.LEFT));
    }
    scroll.addView(menu);
    setContentView(layer);
  }

  void home(String msg) {
    stopGame();
    mode = -1;
    page(true);
    TextView brand = label("OPENFIGHT", 30, Color.WHITE);
    brand.setTypeface(Typeface.create("sans-serif-black", 3));
    brand.setGravity(17);
    brand.setShadowLayer(9, 0, 3, ink);
    View space = new View(this);
    menu.addView(space, new LinearLayout.LayoutParams(-1, dp(0), 1));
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
    button("CAMERA DUEL   /   1v1", 0xde191d1e, this::duel);
    button("CAMPAIGN", 0xde191d1e, () -> missions(false));
    button("SURVIVAL", 0xde191d1e, () -> missions(true));

    button("ARMORY   /   SETTINGS", 0xde191d1e, this::settings);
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
          gun == k ? lime : 0xe4262929,
          () -> {
            gun = k;
            prefs.edit().putInt("gun", gun).apply();
            fx(k);
            settings();
          });
    }
    button("GRAPHICS    /    " + Performance.names[quality], 0xe4262929, this::graphics);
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
        0xe4262929,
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
    button("JOIN   /   " + (shirt ? "BLUE" : "B"), 0xe4262929, () -> request(2));
    button("BACK", 0xe4262929, () -> home(""));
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
    dx = dy = swayX = swayY = 0;
    displayRotation = getWindowManager().getDefaultDisplay().getRotation();
    game = new Battle(infinite ? 0 : stage, mode == 1 || mode == 2 ? 0 : gun, infinite, start);
    game.power = power;
    game.shield = shield;
    game.health += shield * 10;
    root = new FrameLayout(this);
    root.setBackgroundColor(ink);
    SurfaceView surface = new SurfaceView(this);
    if (mode != 0 || ar) root.addView(surface);
    hud = new Hud();
    root.addView(hud.world);
    root.addView(hud.model);
    root.addView(hud);
    setContentView(root);
    heatCheck(e);
    Sensor sensor = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
    boolean motion =
        sensor != null && sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
    gyro = mode == 0 && aim && motion;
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
      final int opponent = mode == 1 ? 1 : 0;
      final boolean duel = mode != 0;
      final boolean range = mode == 3;
      cam.setPreviewCallbackWithBuffer(
          new Camera.PreviewCallback() {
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
              if (duel)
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
      finger = aimFinger = -1;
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
      if (reload >= releaseAt && priorReload < releaseAt) fx(8 + 3 * game.gun);
      if (reload >= .645f && priorReload < .645f) fx(9 + 3 * game.gun);
      if (reload >= .758f && priorReload < .758f) fx(10 + 3 * game.gun);
      priorReload = reload;
      model.pose(
          a,
          l,
          clock,
          Math.min(1, shotAge),
          Math.max(0, reload),
          game.gun == 2 ? 1.38f : game.gun == 1 ? .72f : 1,
          tx - .5f,
          ty - .5f,
          swayX,
          swayY);
    }

    float ox() {
      return gyro || ads ? dx : 0;
    }

    float oy() {
      return gyro || ads ? dy : 0;
    }

    float impactX, impactY;

    void markHit(long time) {
      hit = time;
      impactX = mode == 0 ? tx : .5f;
      impactY = mode == 0 ? ty : .5f;
    }

    boolean locked() {
      long sample = frame;
      return sample != 0 && seen == sample && now() - sample < 110;
    }

    void fire(long t) {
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
        fx(mode == 3 ? gun : 0);
        if (locked()) {
          markHit(t);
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
      shotAge = 0;
      fx(gun);
      if (n >= 0) markHit(t);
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
    }

    void key(Canvas c, float x, float y, float r, String name, boolean active) {
      ball(c, x, y, r, active ? 0xcef0bb59 : 0x920b0e0f);
      ring(c, x, y, r, active ? lime : 0xc8ffffff, 1);
      txt(c, name, x, y + dp(5), 14, active ? 0xff161613 : white);
    }

    void small(Canvas c, String name, float x, float y, float width) {
      box(c, x - width * .5f, y - dp(17), x + width * .5f, y + dp(17), 0xc2141718);
      txt(c, name, x, y + dp(5), 13, white);
    }

    void drawWorld(Canvas c) {
      float w = getWidth(), h = getHeight(), u = w / 2, v = h / 2;
      boolean solo = mode == 0, live = !solo || ar;
      if (!live && scene != null) {
        float z = Math.max(w / scene.getWidth(), h / scene.getHeight());
        float ww = z * scene.getWidth(), hh = z * scene.getHeight();
        bounds.set(u - ww / 2, v - hh / 2, u + ww / 2, v + hh / 2);
        c.drawBitmap(scene, null, bounds, imagePaint);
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
      float dt = old == 0 ? 0 : Math.min(.05f, (t - old) * .001f);
      old = t;
      boolean solo = mode == 0, range = mode == 3, live = !solo || ar;
      boolean ready = !live || (frame > 0 && t - frame < 950);
      if (playing && !pause && ready) {
        if (solo) {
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
        } else if (game.reload > 0) {
          game.reload -= dt;
          if (game.reload <= 0) game.ammo = Battle.mag[game.gun];
        }
        if (held) fire(t);
      }
      if (solo && !pause) world.invalidate();
      weapon(dt);

      float x = tx * w, y = ty * h;
      int col = !solo && locked() ? green : white;
      if (focus > .91f && game.reload <= 0) {
        ball(c, x, y, dp(4), 0x78ff280a);
        ball(c, x, y, dp(2), 0xffff3618);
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
      if (hit > 0 && t - hit < 168) {
        float f = (t - hit) / 168f, hx = impactX * w, hy = impactY * h;
        int alpha = (int) (255 * (1 - f * f));
        float inner = dp(4) + dp(4) * f, outer = inner + dp(5);
        c.save();
        c.translate(hx, hy);
        for (int i = 0; i < 4; i++) {
          line(c, inner, inner, outer, outer, (alpha / 2 << 24) | 0x100e09, dp(3));
          line(c, inner, inner, outer, outer, (alpha << 24) | 0xfff3d4, Math.max(1, dp(1)));
          c.rotate(90);
        }
        c.restore();
      }
      if (burst > 0 && t - burst < 520)
        txt(c, reward, bx * w, by * h - dp(17) - (t - burst) * .06f, 19, lime);
      float top = dp(28), bottom = h - dp(30);
      small(c, solo ? "Ⅱ" : "×", dp(35), top, dp(41));
      String title =
          solo
              ? "WAVE  " + game.wave + (infinite ? "" : " / 3") + "     " + game.score + " PTS"
              : range
                  ? "RANGE    " + me + " / " + shots
                  : "YOU   " + me + "   :   " + them + "   RIVAL";
      small(c, title, u, top, dp(180));
      small(
          c,
          (live ? "CAM " + (t - frame < 1050 ? fps : 0) + "   " : "") + "3D " + model.presentedFps,
          w - dp(83),
          top,
          dp(152));
      if (!ready) small(c, "Starting rear camera…", u, v - dp(46), dp(191));
      else if (!solo) {
        String hint =
            locked()
                ? "LOCKED"
                : range
                    ? "Aim at red or blue"
                    : "Target  " + (shirt ? (mode == 1 ? "BLUE" : "RED") : (mode == 1 ? "B" : "A"));
        if (!ads || locked()) small(c, hint, u, dp(68), dp(155));
      } else if (game.banner > 0)
        small(
            c,
            game.wave % 3 == 0 ? "BOSS INBOUND" : Battle.sectors[game.level].toUpperCase(),
            u,
            dp(69),
            dp(174));
      if (range) {
        small(c, "1v1 DUEL", dp(60), bottom, dp(95));
        small(c, "DRONES", dp(163), bottom, dp(96));
      } else if (solo) {
        small(c, game.health + " HP", dp(56), bottom, dp(82));
        small(
            c, game.emp > 0 ? "EMP  " + (int) Math.ceil(game.emp) : "EMP", dp(144), bottom, dp(80));
      }
      float rad = Math.min(dp(39), h * .107f);
      key(c, w * .902f, h * .704f, rad * 1.12f, "FIRE", held);
      key(c, w * .098f, h * .65f, rad * .86f, "AIM", ads);
      key(c, w * .065f, h * .405f, rad * .64f, "L", peek == -1);
      key(c, w * .155f, h * .405f, rad * .64f, "R", peek == 1);
      small(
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
            bottom + dp(14),
            u - dp(79) + dp(158) * (1 - game.reload * 1000 / Battle.load[game.gun]),
            bottom + dp(17),
            lime);
      small(c, "RELOAD", w - dp(67), bottom, dp(99));
      if (pause) {
        c.drawColor(0xdf101312);
        txt(c, "PAUSED", u, h * .29f, 28, white);
        txt(c, "RESUME", u, h * .50f, 20, lime);
        txt(c, "EXIT TO HANGAR", u, h * .72f, 17, white);
      }
      if (playing && !pause) {
        if (model.limit == 30) postInvalidateDelayed(30);
        else postInvalidateOnAnimation();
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
      if (b < dp(54) && a < dp(66)) {
        if (mode != 0) home("");
        else {
          pause = true;
          clearInput();
          invalidate();
        }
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
        tx = ty = .5f;
        invalidate();
        return true;
      }
      if (b > h - dp(53)) {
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
