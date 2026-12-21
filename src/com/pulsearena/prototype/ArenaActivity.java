package com.pulsearena.prototype;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import java.util.Locale;

public final class ArenaActivity extends Activity {
    private ArenaView arena;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setNavigationBarColor(Color.rgb(8, 15, 26));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        arena = new ArenaView();
        setContentView(arena);
    }

    @Override protected void onPause() {
        if (arena != null) arena.pause();
        super.onPause();
    }

    private enum Screen { READY, PLAYING, PAUSED, RESULTS }

    private final class ArenaView extends View {
        private final int background = 0xff080f1a;
        private final int panel = 0xff101e2d;
        private final int line = 0xff243849;
        private final int white = 0xffeffbf8;
        private final int muted = 0xff91a8b6;
        private final int mint = 0xff70fccb;
        private final int coral = 0xffff8d73;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface regular = Typeface.create("sans-serif", Typeface.NORMAL);
        private final Typeface bold = Typeface.create("sans-serif", Typeface.BOLD);
        private final RectF action = new RectF(28, 599, 332, 653);
        private final RectF pauseButton = new RectF(278, 37, 334, 81);
        private final Path hexagon = new Path();
        private final SharedPreferences scores = getSharedPreferences("scores", MODE_PRIVATE);
        private Screen screen = Screen.READY;
        private CoreRush round;
        private long startedAt;
        private long carriedElapsed;
        private long flashUntil;
        private int flashCell = -1;
        private boolean flashHit;
        private long displayedSeconds = -1;
        private String displayedTime = "";
        private int best = scores.getInt("best", 0);
        private float scale = 1;
        private float offsetX;
        private float offsetY;

        ArenaView() {
            super(ArenaActivity.this);
            setClickable(true);
            setContentDescription("Pulse Arena, Core Rush");
        }

        @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            scale = Math.min(width / 360f, height / 720f);
            offsetX = (width - 360 * scale) / 2;
            offsetY = (height - 720 * scale) / 2;
        }

        private long elapsed(long now) {
            return carriedElapsed + (screen == Screen.PLAYING ? now - startedAt : 0);
        }

        private void start(long now) {
            round = new CoreRush(now);
            carriedElapsed = 0;
            startedAt = now;
            flashUntil = 0;
            screen = Screen.PLAYING;
        }

        void pause() {
            if (screen == Screen.PLAYING) {
                long now = SystemClock.elapsedRealtime();
                carriedElapsed = elapsed(now);
                if (carriedElapsed >= CoreRush.DURATION) finish();
                else screen = Screen.PAUSED;
                invalidate();
            }
        }

        private void finish() {
            screen = Screen.RESULTS;
            if (round.score > best) {
                best = round.score;
                scores.edit().putInt("best", best).apply();
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            long now = SystemClock.elapsedRealtime();
            if (screen == Screen.PLAYING && elapsed(now) >= CoreRush.DURATION) finish();
            canvas.drawColor(background);
            canvas.save();
            canvas.translate(offsetX, offsetY);
            canvas.scale(scale, scale);
            if (screen == Screen.PLAYING) {
                drawMatch(canvas, now);
                postInvalidateDelayed(33);
            } else {
                drawMenu(canvas, now);
            }
            canvas.restore();
        }

        private void drawMenu(Canvas canvas, long now) {
            boolean ready = screen == Screen.READY;
            boolean results = screen == Screen.RESULTS;
            String heading = ready ? "Pulse Arena" : results ? "Round complete" : "Paused";
            label(canvas, "CORE RUSH", 28, 71, 13, mint, true);
            label(canvas, heading, 28, 124, ready ? 46 : 36, white, true);

            paint.setShader(new LinearGradient(0, 155, 0, 412, 0xff163443, panel, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(28, 155, 332, 412, 24, 24, paint);
            paint.setShader(null);
            for (int i = 0; i < 4; i++) {
                color(0xff234657);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1);
                canvas.drawCircle(180, 283, 42 + i * 15, paint);
                paint.setStyle(Paint.Style.FILL);
            }
            if (results) {
                box(canvas, 106, 252, 254, 311, 18, panel);
                centered(canvas, Integer.toString(round.score), 180, 294, 39, mint, true);
            } else {
                drawCore(canvas, 180, 283, 35, 1, mint);
            }

            if (ready) {
                label(canvas, "Tap the glowing cores.", 28, 463, 21, white, true);
                label(canvas, "Three phases. 90 seconds.", 28, 494, 15, muted, false);
                label(canvas, "Personal best  " + best, 28, 544, 16, muted, true);
            } else if (results) {
                label(canvas, "Hits  " + round.hits + "      Missed taps  " + round.misses,
                        28, 474, 18, white, true);
                label(canvas, "Personal best  " + best, 28, 513, 16, muted, true);
            } else {
                label(canvas, "Score  " + round.score, 28, 474, 20, white, true);
                label(canvas, timer(elapsed(now)) + " remaining", 28, 506, 16, muted, false);
            }
            box(canvas, action.left, action.top, action.right, action.bottom, 14, mint);
            centered(canvas, ready ? "Start practice" : results ? "Play again" : "Resume",
                    180, 632, 17, background, true);
        }

        private void drawMatch(Canvas canvas, long now) {
            long elapsed = elapsed(now);
            round.advance(elapsed);
            label(canvas, "CORE RUSH", 28, 64, 14, mint, true);
            box(canvas, 278, 37, 334, 81, 11, panel);
            centered(canvas, "Pause", 306, 64, 13, white, true);

            label(canvas, "SCORE", 28, 107, 11, muted, true);
            label(canvas, Integer.toString(round.score), 28, 141, 30, white, true);
            centered(canvas, "PHASE", 180, 107, 11, muted, true);
            centered(canvas, round.phase(elapsed) + " / 3", 180, 141, 25, white, true);
            centered(canvas, "TIME", 298, 107, 11, muted, true);
            centered(canvas, timer(elapsed), 298, 141, 25, elapsed >= 80_000 ? coral : white, true);
            box(canvas, 28, 158, 332, 162, 2, line);
            box(canvas, 28, 158, 28 + 304 * (1 - elapsed / (float) CoreRush.DURATION), 162, 2, mint);

            for (int cell = 0; cell < CoreRush.COLUMNS * CoreRush.ROWS; cell++) {
                float x = 76 + (cell % CoreRush.COLUMNS) * 104;
                float y = 243 + (cell / CoreRush.COLUMNS) * 91;
                int tile = now < flashUntil && cell == flashCell
                        ? (flashHit ? 0xff214b43 : 0xff552e33) : panel;
                box(canvas, x - 47, y - 40, x + 47, y + 40, 13, tile);
                if (cell == round.cell) {
                    float remaining = 1 - (elapsed - round.spawnedAt) / (float) round.targetLifetime;
                    drawCore(canvas, x, y, 24, remaining, mint);
                } else {
                    color(line);
                    canvas.drawCircle(x, y, 3, paint);
                }
            }
            label(canvas, "STREAK  " + round.streak, 28, 625, 13, muted, true);
            if (now < flashUntil && flashHit) {
                centered(canvas, "+" + round.lastAward, 286, 625, 21, mint, true);
            }
        }

        private void drawCore(Canvas canvas, float x, float y, float radius, float remaining, int accent) {
            color(0xff244f4b);
            canvas.drawCircle(x, y, radius + 7, paint);
            color(accent);
            paint.setStrokeWidth(2);
            paint.setStyle(Paint.Style.STROKE);
            float edge = radius + 7;
            canvas.drawArc(x - edge, y - edge, x + edge, y + edge, -90, 360 * remaining, false, paint);
            paint.setStyle(Paint.Style.FILL);
            hexagon.reset();
            for (int vertex = 0; vertex < 6; vertex++) {
                double angle = Math.PI * vertex / 3 - Math.PI / 2;
                float px = x + radius * (float) Math.cos(angle);
                float py = y + radius * (float) Math.sin(angle);
                if (vertex == 0) hexagon.moveTo(px, py);
                else hexagon.lineTo(px, py);
            }
            hexagon.close();
            canvas.drawPath(hexagon, paint);
            color(0xff123d3d);
            canvas.drawCircle(x, y, radius * 0.29f, paint);
        }

        private String timer(long elapsed) {
            long seconds = Math.max(0, (CoreRush.DURATION - elapsed + 999) / 1_000);
            if (seconds != displayedSeconds) {
                displayedSeconds = seconds;
                displayedTime = String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            }
            return displayedTime;
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() != MotionEvent.ACTION_UP) return true;
            float x = (event.getX() - offsetX) / scale;
            float y = (event.getY() - offsetY) / scale;
            long now = SystemClock.elapsedRealtime();
            if (screen == Screen.PLAYING) {
                if (pauseButton.contains(x, y)) pause();
                else tapBoard(x, y, now);
            } else if (action.contains(x, y)) {
                if (screen == Screen.PAUSED) {
                    startedAt = now;
                    screen = Screen.PLAYING;
                } else start(now);
            }
            performClick();
            invalidate();
            return true;
        }

        @Override public boolean performClick() {
            return super.performClick();
        }

        private void tapBoard(float x, float y, long now) {
            if (x < 29 || x >= 341 || y < 203 || y >= 567) return;
            float localX = x - 29;
            float localY = y - 203;
            if (localX % 104 >= 94 || localY % 91 >= 80) return;
            int column = (int) (localX / 104);
            int row = (int) (localY / 91);
            long elapsed = elapsed(now);
            if (elapsed >= CoreRush.DURATION) {
                finish();
                return;
            }
            flashCell = row * CoreRush.COLUMNS + column;
            flashHit = round.tap(flashCell, elapsed);
            flashUntil = now + 180;
            if (flashHit) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }

        private void color(int value) { paint.setColor(value); }

        private void box(Canvas canvas, float left, float top, float right, float bottom,
                         float radius, int fill) {
            color(fill);
            canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
        }

        private void label(Canvas canvas, String text, float x, float y, float size, int fill, boolean strong) {
            text(canvas, text, x, y, size, fill, strong, Paint.Align.LEFT);
        }

        private void centered(Canvas canvas, String text, float x, float y, float size, int fill, boolean strong) {
            text(canvas, text, x, y, size, fill, strong, Paint.Align.CENTER);
        }

        private void text(Canvas canvas, String text, float x, float y, float size, int fill, boolean strong,
                          Paint.Align alignment) {
            color(fill);
            paint.setTextSize(size);
            paint.setTypeface(strong ? bold : regular);
            paint.setTextAlign(alignment);
            canvas.drawText(text, x, y, paint);
        }
    }
}
