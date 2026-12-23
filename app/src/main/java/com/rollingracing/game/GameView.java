package com.rollingracing.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class GameView extends SurfaceView implements Runnable {
    private Thread thread;
    private volatile boolean running;
    private final SurfaceHolder holder;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rng = new Random();
    private final SoundEngine sound = new SoundEngine();

    // Language: 0=ITA, 1=ENG
    private int lang = 0;
    private boolean showHelp = false;

    // Screen states: 0=MENU, 1=LIGHTS, 2=PLAY, 3=PODIUM
    private int state = 0;
    private int trackId = 0; // 0=PONZA, 1=GOLDSTONE, 2=SUORA
    private int maxLaps = 2;
    private int humanCount = 2;
    private final String[] names = {"Giacomo", "Silvia", "CPU 3", "CPU 4"};
    private final int[] carColors = {
        Color.rgb(255, 214, 10),  // yellow
        Color.rgb(229, 57, 53),   // red
        Color.rgb(30, 136, 229),  // blue
        Color.rgb(67, 160, 71)    // green
    };

    private static class Car {
        int id;
        String name;
        int color;
        boolean human;
        int tile = 0;
        int lap = 0;
        int totalProgress = 0;
        boolean turboReady = true;
        int turboCharge = 3; // 3 dots red = ready
        float spinAngle = 0f;
        int spinStepsLeft = 0;
        int spinDir = 1;
        float x, y;
        boolean finished = false;
    }

    private static class Item {
        int type; // 0=oil, 1=seagull, 2=gas
        int tile;
        float x, y;
    }

    private final List<PointF> tiles = new ArrayList<>();
    private final List<Car> cars = new ArrayList<>();
    private final List<Item> items = new ArrayList<>();
    private int turn = 0;
    private int diceValue = 1;
    private boolean turboArmed = false;
    private boolean rolling = false;
    private boolean moving = false;
    private int moveStepsLeft = 0;
    private int moveDir = 1;
    private float animTimer = 0f;
    private float lightsTimer = 3.0f;
    private boolean seagullPickTarget = false;
    private Item activeSeagull = null;
    private String bannerText = "";
    private float bannerTimer = 0f;
    private float time = 0f;

    // UI hitboxes (recomputed on draw)
    private final RectF btnStart = new RectF();
    private final RectF btnHelp = new RectF();
    private final RectF btnLang = new RectF();
    private final RectF btnMusic = new RectF();
    private final RectF btnRoll = new RectF();
    private final RectF btnTurbo = new RectF();
    private final RectF btnMenu = new RectF();
    private final RectF[] trackBtns = {new RectF(), new RectF(), new RectF()};
    private final RectF[] lapBtns = {new RectF(), new RectF(), new RectF()};
    private final RectF[] humanBtns = {new RectF(), new RectF(), new RectF(), new RectF(), new RectF()};

    public GameView(Context ctx) {
        super(ctx);
        holder = getHolder();
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        sound.startMusic(-1);
    }

    public void resume() {
        running = true;
        thread = new Thread(this);
        thread.start();
    }

    public void pause() {
        running = false;
        sound.stopMusic();
        if (thread != null) {
            try { thread.join(); } catch (InterruptedException ignored) {}
        }
    }

    @Override
    public void run() {
        long last = System.nanoTime();
        while (running) {
            long now = System.nanoTime();
            float dt = Math.min(0.05f, (now - last) / 1_000_000_000f);
            last = now;
            update(dt);
            if (holder.getSurface().isValid()) {
                Canvas c = holder.lockCanvas();
                if (c != null) {
                    drawGame(c);
                    holder.unlockCanvasAndPost(c);
                }
            }
        }
    }

    private void buildTrack(int w, int h) {
        tiles.clear();
        float cx = w * 0.5f;
        float cy = h * 0.43f;
        if (trackId == 0) {
            // PONZA: 6 + 4 + 6 + 4 = 20 tiles oval
            float rx = w * 0.34f, ry = h * 0.23f;
            for (int i = 0; i < 6; i++) tiles.add(new PointF(cx - rx * 0.65f + i * (rx * 1.3f / 5f), cy + ry));
            for (int i = 0; i < 4; i++) {
                float a = (float) (Math.PI * 0.5 - (i + 1) * (Math.PI / 5.0));
                tiles.add(new PointF(cx + rx * 0.65f + (float) Math.cos(a) * ry * 0.85f, cy + (float) Math.sin(a) * ry));
            }
            for (int i = 0; i < 6; i++) tiles.add(new PointF(cx + rx * 0.65f - i * (rx * 1.3f / 5f), cy - ry));
            for (int i = 0; i < 4; i++) {
                float a = (float) (-Math.PI * 0.5 - (i + 1) * (Math.PI / 5.0));
                tiles.add(new PointF(cx - rx * 0.65f + (float) Math.cos(a) * ry * 0.85f, cy + (float) Math.sin(a) * ry));
            }
        } else if (trackId == 1) {
            // GOLDSTONE: figure-8 sharing center tile (26 tiles)
            float r = Math.min(w, h) * 0.22f;
            int n = 13;
            for (int i = 0; i < n; i++) {
                double a = (i / (double) n) * Math.PI * 2.0 - Math.PI * 0.5;
                tiles.add(new PointF(cx - r * 1.15f + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r));
            }
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 0.5 - (i / (double) n) * Math.PI * 2.0;
                tiles.add(new PointF(cx + r * 1.15f + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r));
            }
        } else {
            // SUORA: technical Monaco-style 36 tiles
            int n = 36;
            for (int i = 0; i < n; i++) {
                double a = (i / (double) n) * Math.PI * 2.0;
                double wobble = 1.0 + 0.24 * Math.sin(3 * a) + 0.14 * Math.cos(5 * a);
                float x = cx + (float) (Math.cos(a) * w * 0.34 * wobble);
                float y = cy + (float) (Math.sin(a) * h * 0.24 * wobble);
                tiles.add(new PointF(x, y));
            }
        }
    }

    private void startRace(int w, int h) {
        buildTrack(w, h);
        cars.clear();
        for (int i = 0; i < 4; i++) {
            Car car = new Car();
            car.id = i;
            car.human = i < humanCount;
            car.name = names[i];
            car.color = carColors[i];
            car.tile = 0;
            car.lap = 0;
            car.totalProgress = 0;
            car.turboReady = true;
            car.turboCharge = 3;
            PointF pt = tiles.get(0);
            car.x = pt.x;
            car.y = pt.y;
            cars.add(car);
        }
        items.clear();
        int oilCount = trackId == 0 ? 2 : (trackId == 1 ? 3 : 4);
        int gullCount = trackId == 0 ? 1 : (trackId == 1 ? 2 : 3);
        int gasCount = trackId == 0 ? 2 : (trackId == 1 ? 3 : 4);
        spawnItems(0, oilCount);
        spawnItems(1, gullCount);
        spawnItems(2, gasCount);

        turn = 0;
        turboArmed = false;
        moving = false;
        rolling = false;
        seagullPickTarget = false;
        lightsTimer = 3.0f;
        state = 1;
        sound.stopMusic();
        sound.startMusic(trackId);
    }

    private void spawnItems(int type, int count) {
        for (int k = 0; k < count; k++) {
            for (int tries = 0; tries < 40; tries++) {
                int t = 1 + rng.nextInt(Math.max(1, tiles.size() - 1));
                boolean occupied = false;
                for (Item it : items) if (it.tile == t) { occupied = true; break; }
                if (!occupied) {
                    Item it = new Item();
                    it.type = type;
                    it.tile = t;
                    PointF pt = tiles.get(t);
                    it.x = pt.x;
                    it.y = pt.y;
                    items.add(it);
                    break;
                }
            }
        }
    }

    private void update(float dt) {
        time += dt;
        if (bannerTimer > 0) bannerTimer -= dt;

        if (state == 1) {
            lightsTimer -= dt;
            if (lightsTimer <= 0) {
                state = 2;
                sound.playStartGreen();
                showBanner(lang == 0 ? "VIA!" : "GO!");
            }
            return;
        }

        if (state != 2) return;

        Car current = cars.get(turn);

        // AI auto turn
        if (!current.human && !moving && !rolling && !seagullPickTarget) {
            animTimer += dt;
            if (animTimer > 0.75f) {
                animTimer = 0f;
                if (current.turboReady && rng.nextFloat() < 0.35f) turboArmed = true;
                triggerRoll();
            }
        }

        if (moving) {
            animTimer += dt;
            if (animTimer >= 0.42f) {
                animTimer = 0f;
                stepCar(current, moveDir);
                moveStepsLeft--;

                // Pass-over seagull check
                for (Item it : items) {
                    if (it.type == 1 && it.tile == current.tile) {
                        sound.playSeagull();
                        activeSeagull = it;
                        if (current.human) {
                            seagullPickTarget = true;
                            moving = false;
                            showBanner(lang == 0 ? "TOCCA UN'AUTO!" : "TAP A CAR!");
                            return;
                        } else {
                            int targetId = (current.id + 1 + rng.nextInt(3)) % 4;
                            hitCarBySeagull(cars.get(targetId));
                        }
                        break;
                    }
                }

                if (moveStepsLeft <= 0) {
                    moving = false;
                    resolveLanding(current);
                    if (state == 2 && !seagullPickTarget) nextTurn();
                }
            }
        }

        // Smooth visual interpolation
        for (int i = 0; i < cars.size(); i++) {
            Car c = cars.get(i);
            PointF pt = tiles.get(c.tile);
            float ox = (i % 2 == 0 ? -10 : 10);
            float oy = (i < 2 ? -8 : 8);
            c.x += (pt.x + ox - c.x) * Math.min(1f, dt * 10f);
            c.y += (pt.y + oy - c.y) * Math.min(1f, dt * 10f);
            if (c.spinStepsLeft > 0) {
                c.spinAngle += dt * 18f;
                c.spinStepsLeft--;
            } else {
                c.spinAngle = 0f;
            }
        }
    }

    private void triggerRoll() {
        if (moving || seagullPickTarget) return;
        Car c = cars.get(turn);
        diceValue = 1 + rng.nextInt(6);
        int steps = turboArmed ? diceValue * 2 : diceValue;
        if (turboArmed) {
            c.turboReady = false;
            c.turboCharge = 0;
        }
        sound.playEngine(trackId, turboArmed);
        turboArmed = false;
        moving = true;
        moveDir = 1;
        moveStepsLeft = steps;
        animTimer = 0.42f;
    }

    private void stepCar(Car c, int dir) {
        int n = tiles.size();
        int prevTile = c.tile;
        c.tile = (c.tile + dir + n) % n;
        c.totalProgress += dir;
        if (dir > 0 && c.tile < prevTile) {
            c.lap++;
            c.turboReady = true;
            c.turboCharge = 3;
            spawnItems(0, trackId == 0 ? 2 : (trackId == 1 ? 3 : 4));
            spawnItems(2, 1);
            if (c.lap == maxLaps - 1) {
                sound.playLastLap();
                showBanner(lang == 0 ? "ULTIMO GIRO!" : "FINAL LAP!");
            }
            if (c.lap >= maxLaps) {
                c.finished = true;
                state = 3;
                sound.playStartGreen();
            }
        }
    }

    private void resolveLanding(Car c) {
        for (int i = items.size() - 1; i >= 0; i--) {
            Item it = items.get(i);
            if (it.tile != c.tile) continue;
            if (it.type == 2) {
                // Gas can
                c.turboReady = true;
                c.turboCharge = 3;
                sound.playGasPickup();
                items.remove(i);
                showBanner(lang == 0 ? "TURBO CARICO!" : "TURBO FULL!");
            } else if (it.type == 0) {
                // Oil slick
                sound.playOilSpin();
                items.remove(i);
                int dir = rng.nextBoolean() ? 1 : -1;
                c.spinStepsLeft = 40;
                for (int s = 0; s < 4; s++) stepCar(c, dir);
                showBanner(lang == 0 ? "TESTACODA!" : "SPIN OUT!");
                // Chain collision
                for (Car other : cars) {
                    if (other.id != c.id && other.tile == c.tile) {
                        other.spinStepsLeft = 28;
                        int od = rng.nextBoolean() ? 1 : -1;
                        stepCar(other, od);
                        stepCar(other, od);
                    }
                }
            }
        }
    }

    private void hitCarBySeagull(Car target) {
        stepCar(target, -1);
        stepCar(target, -1);
        if (activeSeagull != null) {
            activeSeagull.tile = 1 + rng.nextInt(Math.max(1, tiles.size() - 1));
            PointF pt = tiles.get(activeSeagull.tile);
            activeSeagull.x = pt.x;
            activeSeagull.y = pt.y;
            activeSeagull = null;
        }
        seagullPickTarget = false;
        showBanner(lang == 0 ? "COLPITO!" : "HIT!");
    }

    private void nextTurn() {
        turn = (turn + 1) % 4;
        Car c = cars.get(turn);
        if (!c.turboReady) {
            c.turboCharge = Math.min(3, c.turboCharge + 1);
            if (c.turboCharge >= 3) c.turboReady = true;
        }
    }

    private void showBanner(String txt) {
        bannerText = txt;
        bannerTimer = 2.0f;
    }

    private void drawGame(Canvas c) {
        int w = c.getWidth(), h = c.getHeight();
        if (state == 0) {
            drawMenu(c, w, h);
        } else if (state == 3) {
            drawPodium(c, w, h);
        } else {
            drawRace(c, w, h);
        }
        if (showHelp) drawHelpModal(c, w, h);
    }

    private void drawMenu(Canvas c, int w, int h) {
        // Amiga-style gradient bars
        c.drawColor(Color.rgb(20, 28, 72));
        p.setColor(Color.rgb(34, 48, 118));
        for (int y = 0; y < h; y += 28) c.drawRect(0, y, w, y + 10, p);

        // Title
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(h * 0.11f);
        p.setColor(Color.BLACK);
        c.drawText("ROLLING RACING", w * 0.5f + 4, h * 0.18f + 4, p);
        p.setColor(Color.rgb(255, 224, 60));
        c.drawText("ROLLING RACING", w * 0.5f, h * 0.18f, p);

        // Track selector
        String[] tNames = {"PONZA", "GOLDSTONE", "SUORA"};
        for (int i = 0; i < 3; i++) {
            float bx = w * 0.18f + i * w * 0.22f;
            trackBtns[i].set(bx, h * 0.27f, bx + w * 0.20f, h * 0.37f);
            drawButton(c, trackBtns[i], tNames[i], trackId == i ? Color.rgb(255, 160, 0) : Color.rgb(65, 80, 140), Color.WHITE, h * 0.04f);
        }

        // Human count
        for (int i = 0; i <= 4; i++) {
            float bx = w * 0.18f + i * w * 0.13f;
            humanBtns[i].set(bx, h * 0.43f, bx + w * 0.11f, h * 0.52f);
            drawButton(c, humanBtns[i], i + " H", humanCount == i ? Color.rgb(67, 160, 71) : Color.rgb(65, 80, 140), Color.WHITE, h * 0.036f);
        }

        // Laps
        for (int i = 0; i < 3; i++) {
            float bx = w * 0.24f + i * w * 0.18f;
            lapBtns[i].set(bx, h * 0.57f, bx + w * 0.16f, h * 0.66f);
            drawButton(c, lapBtns[i], (i + 1) + (lang == 0 ? " GIRI" : " LAPS"), maxLaps == i + 1 ? Color.rgb(30, 136, 229) : Color.rgb(65, 80, 140), Color.WHITE, h * 0.036f);
        }

        // Bottom controls
        btnStart.set(w * 0.32f, h * 0.72f, w * 0.68f, h * 0.85f);
        drawButton(c, btnStart, lang == 0 ? "GIOCA!" : "PLAY!", Color.rgb(229, 57, 53), Color.WHITE, h * 0.055f);

        btnHelp.set(w * 0.05f, h * 0.86f, w * 0.28f, h * 0.95f);
        drawButton(c, btnHelp, lang == 0 ? "COME SI GIOCA" : "HOW TO PLAY", Color.rgb(80, 90, 140), Color.WHITE, h * 0.032f);

        btnLang.set(w * 0.38f, h * 0.86f, w * 0.62f, h * 0.95f);
        drawButton(c, btnLang, lang == 0 ? "LINGUA: ITA" : "LANG: ENG", Color.rgb(80, 90, 140), Color.WHITE, h * 0.032f);

        btnMusic.set(w * 0.72f, h * 0.86f, w * 0.95f, h * 0.95f);
        drawButton(c, btnMusic, sound.isEnabled() ? "AUDIO: ON" : "AUDIO: OFF", sound.isEnabled() ? Color.rgb(0, 150, 136) : Color.GRAY, Color.WHITE, h * 0.032f);
    }

    private void drawRace(Canvas c, int w, int h) {
        // Background by track theme
        if (trackId == 0) c.drawColor(Color.rgb(104, 159, 56));      // Ponza country grass
        else if (trackId == 1) c.drawColor(Color.rgb(46, 125, 50));  // Goldstone English lawn
        else c.drawColor(Color.rgb(2, 119, 189));                    // Suora Monaco sea

        // Track tiles
        for (int i = 0; i < tiles.size(); i++) {
            PointF pt = tiles.get(i);
            p.setColor(Color.argb(90, 0, 0, 0));
            c.drawCircle(pt.x + 4, pt.y + 4, 24, p);
            p.setColor(i == 0 ? Color.rgb(255, 235, 59) : Color.rgb(75, 78, 86));
            c.drawCircle(pt.x, pt.y, 23, p);
            p.setColor(Color.WHITE);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2);
            c.drawCircle(pt.x, pt.y, 23, p);
            p.setStyle(Paint.Style.FILL);
        }

        // Items
        for (Item it : items) {
            PointF pt = tiles.get(it.tile);
            if (it.type == 0) {
                p.setColor(Color.BLACK);
                c.drawOval(new RectF(pt.x - 14, pt.y - 9, pt.x + 14, pt.y + 9), p);
            } else if (it.type == 1) {
                p.setColor(Color.WHITE);
                c.drawCircle(pt.x, pt.y - 4 + (float) Math.sin(time * 8) * 3, 9, p);
                p.setColor(Color.rgb(255, 160, 0));
                c.drawCircle(pt.x + 7, pt.y - 4, 3, p);
            } else {
                p.setColor(Color.rgb(0, 188, 212));
                c.drawRect(pt.x - 9, pt.y - 12, pt.x + 9, pt.y + 10, p);
            }
        }

        // Cars
        for (Car car : cars) {
            c.save();
            c.translate(car.x, car.y);
            c.rotate((float) Math.toDegrees(car.spinAngle));
            p.setColor(Color.argb(110, 0, 0, 0));
            c.drawRoundRect(new RectF(-15, -7, 19, 13), 5, 5, p);
            p.setColor(car.color);
            c.drawRoundRect(new RectF(-17, -10, 17, 10), 5, 5, p);
            p.setColor(Color.WHITE);
            p.setTextSize(16);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.valueOf(car.id + 1), 0, 6, p);
            c.restore();
        }

        // Start lights overlay
        if (state == 1) {
            p.setColor(Color.argb(170, 0, 0, 0));
            c.drawRoundRect(new RectF(w * 0.42f, h * 0.25f, w * 0.58f, h * 0.55f), 16, 16, p);
            int lit = 3 - (int) Math.ceil(lightsTimer);
            for (int i = 0; i < 3; i++) {
                p.setColor(i < lit ? Color.RED : Color.DKGRAY);
                c.drawCircle(w * 0.5f, h * 0.31f + i * h * 0.08f, h * 0.03f, p);
            }
        }

        // Banner
        if (bannerTimer > 0) {
            p.setColor(Color.argb(200, 0, 0, 0));
            c.drawRect(w * 0.25f, h * 0.04f, w * 0.75f, h * 0.14f, p);
            p.setColor(Color.rgb(255, 235, 59));
            p.setTextSize(h * 0.06f);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(bannerText, w * 0.5f, h * 0.11f, p);
        }

        // Bottom HUD bar
        p.setColor(Color.rgb(24, 26, 36));
        c.drawRect(0, h * 0.80f, w, h, p);

        Car cur = cars.get(turn);
        p.setColor(cur.color);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(h * 0.048f);
        c.drawText(cur.name + "  L" + (cur.lap + 1) + "/" + maxLaps, w * 0.03f, h * 0.91f, p);

        // Turbo dots
        for (int i = 0; i < 3; i++) {
            p.setColor(i < cur.turboCharge ? Color.RED : Color.DKGRAY);
            c.drawCircle(w * 0.43f + i * w * 0.04f, h * 0.90f, h * 0.025f, p);
        }

        // Turbo button
        btnTurbo.set(w * 0.56f, h * 0.83f, w * 0.71f, h * 0.97f);
        int tCol = !cur.turboReady ? Color.GRAY : (turboArmed ? Color.rgb(0, 229, 255) : Color.rgb(2, 136, 209));
        drawButton(c, btnTurbo, "TURBO", tCol, Color.WHITE, h * 0.038f);

        // Dice display
        p.setColor(Color.WHITE);
        c.drawRoundRect(new RectF(w * 0.74f, h * 0.83f, w * 0.82f, h * 0.97f), 10, 10, p);
        p.setColor(Color.BLACK);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(h * 0.07f);
        c.drawText(String.valueOf(diceValue), w * 0.78f, h * 0.925f, p);

        // Roll button
        btnRoll.set(w * 0.84f, h * 0.83f, w * 0.97f, h * 0.97f);
        drawButton(c, btnRoll, lang == 0 ? "VAI!" : "GO!", Color.rgb(229, 57, 53), Color.WHITE, h * 0.045f);
    }

    private void drawPodium(Canvas c, int w, int h) {
        c.drawColor(Color.rgb(28, 32, 64));
        List<Car> ranked = new ArrayList<>(cars);
        Collections.sort(ranked, Comparator.comparingInt((Car a) -> a.totalProgress).reversed());
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(Color.rgb(255, 224, 60));
        p.setTextSize(h * 0.09f);
        c.drawText(ranked.get(0).name + " WINS!", w * 0.5f, h * 0.22f, p);

        float[] px = {w * 0.5f, w * 0.28f, w * 0.72f};
        float[] ph = {h * 0.34f, h * 0.24f, h * 0.18f};
        for (int i = 0; i < 3; i++) {
            p.setColor(ranked.get(i).color);
            c.drawRect(px[i] - w * 0.09f, h * 0.75f - ph[i], px[i] + w * 0.09f, h * 0.75f, p);
            p.setColor(Color.WHITE);
            p.setTextSize(h * 0.04f);
            c.drawText((i + 1) + ". " + ranked.get(i).name, px[i], h * 0.75f - ph[i] - 14, p);
        }

        btnMenu.set(w * 0.36f, h * 0.82f, w * 0.64f, h * 0.93f);
        drawButton(c, btnMenu, lang == 0 ? "MENU" : "MENU", Color.rgb(229, 57, 53), Color.WHITE, h * 0.045f);
    }

    private void drawHelpModal(Canvas c, int w, int h) {
        p.setColor(Color.argb(235, 16, 20, 40));
        c.drawRoundRect(new RectF(w * 0.10f, h * 0.10f, w * 0.90f, h * 0.90f), 18, 18, p);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(h * 0.05f);
        c.drawText(lang == 0 ? "COME SI GIOCA" : "HOW TO PLAY", w * 0.5f, h * 0.22f, p);
        p.setTextSize(h * 0.032f);
        c.drawText(lang == 0 ? "Tira il dado per avanzare. TURBO raddoppia il dado (ricarica in 3 turni)." : "Roll to move. TURBO doubles your roll (recharges in 3 turns).", w * 0.5f, h * 0.38f, p);
        c.drawText(lang == 0 ? "Olio: testacoda di 4 caselle! Gabbiano: colpisce un'auto (-2)." : "Oil: spin out 4 tiles! Seagull: hit another car (-2).", w * 0.5f, h * 0.48f, p);
        c.drawText(lang == 0 ? "Tanica azzurra: ricarica istantanea del TURBO." : "Blue gas can: instant TURBO recharge.", w * 0.5f, h * 0.58f, p);
        c.drawText(lang == 0 ? "Tocca ovunque per chiudere" : "Tap anywhere to close", w * 0.5f, h * 0.78f, p);
    }

    private void drawButton(Canvas c, RectF r, String text, int bg, int fg, float textSize) {
        p.setColor(bg);
        c.drawRoundRect(r, 12, 12, p);
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        c.drawRoundRect(r, 12, 12, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(fg);
        p.setTextSize(textSize);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(text, r.centerX(), r.centerY() + textSize * 0.34f, p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_DOWN) return true;
        float x = e.getX(), y = e.getY();
        if (showHelp) { showHelp = false; return true; }

        if (state == 0) {
            for (int i = 0; i < 3; i++) if (trackBtns[i].contains(x, y)) trackId = i;
            for (int i = 0; i <= 4; i++) if (humanBtns[i].contains(x, y)) humanCount = i;
            for (int i = 0; i < 3; i++) if (lapBtns[i].contains(x, y)) maxLaps = i + 1;
            if (btnStart.contains(x, y)) startRace(getWidth(), getHeight());
            if (btnHelp.contains(x, y)) showHelp = true;
            if (btnLang.contains(x, y)) lang = 1 - lang;
            if (btnMusic.contains(x, y)) {
                sound.setEnabled(!sound.isEnabled());
                if (sound.isEnabled()) sound.startMusic(-1);
            }
        } else if (state == 2) {
            if (seagullPickTarget) {
                for (Car car : cars) {
                    if (car.id != turn && Math.hypot(x - car.x, y - car.y) < 42) {
                        hitCarBySeagull(car);
                        nextTurn();
                        return true;
                    }
                }
            }
            Car cur = cars.get(turn);
            if (cur.human && !moving) {
                if (btnTurbo.contains(x, y) && cur.turboReady) turboArmed = !turboArmed;
                if (btnRoll.contains(x, y)) triggerRoll();
            }
        } else if (state == 3) {
            if (btnMenu.contains(x, y)) {
                state = 0;
                sound.stopMusic();
                sound.startMusic(-1);
            }
        }
        return true;
    }
}
