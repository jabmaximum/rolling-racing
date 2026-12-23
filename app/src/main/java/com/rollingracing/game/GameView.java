package com.rollingracing.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.EditText;
import android.app.AlertDialog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class GameView extends SurfaceView implements Runnable {
    private Thread thread;
    private volatile boolean running;
    private final SurfaceHolder holder;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rng = new Random();
    private final AmigaAudioEngine audio = new AmigaAudioEngine();

    // 0=ITA, 1=ENG
    private int lang = 0;
    private boolean showHelp = false;

    // 0=MENU, 1=LIGHTS, 2=PLAY, 3=PODIUM
    private int state = 0;
    private int trackId = 0; // 0=PONZA, 1=GOLDSTONE, 2=SUORA
    private int maxLaps = 2;
    private int humanCount = 2;
    private final String[] names = {"GIACOMO", "SILVIA", "PILOTA 3", "PILOTA 4"};
    private final int[] carColors = {
        Color.rgb(255, 214, 10),  // Gialla
        Color.rgb(229, 57, 53),   // Rossa
        Color.rgb(30, 136, 229),  // Blu
        Color.rgb(67, 160, 71)    // Verde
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
        int turboCharge = 3;
        float spinAngle = 0f;
        float spinTimer = 0f;
        float wheelPhase = 0f;
        float x, y, heading = 0f;
        boolean finished = false;
        int smokeTimer = 0;
        int brakeSmokeTimer = 0;
    }

    private static class Item {
        int type; // 0=oil, 1=seagull, 2=gas
        int tile;
        float x, y;
        float flightTimer = 0f;
        float targetX, targetY;
        boolean flying = false;
    }

    private static class Particle {
        float x, y, vx, vy, r, life, maxLife;
        int color;
    }

    private static class FlagBanner {
        String label;
        int color;
        float timer;
    }

    private final List<PointF> tiles = new ArrayList<>();
    private final List<Car> cars = new ArrayList<>();
    private final List<Item> items = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private FlagBanner activeFlag = null;

    private int turn = 0;
    private int diceValue = 1;
    private float diceSpin = 0f;
    private boolean rollingAnim = false;
    private float rollTimer = 0f;
    private boolean turboArmed = false;
    private boolean moving = false;
    private int moveStepsLeft = 0;
    private float stepTimer = 0f;
    private float lightsTimer = 3.0f;
    private boolean seagullPickTarget = false;
    private Item activeSeagull = null;
    private String bannerText = "";
    private float bannerTimer = 0f;
    private float time = 0f;
    private boolean lastLapTriggered = false;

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
    private final RectF[] nameBtns = {new RectF(), new RectF(), new RectF(), new RectF()};

    public GameView(Context ctx) {
        super(ctx);
        holder = getHolder();
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        strokeP.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        strokeP.setStyle(Paint.Style.STROKE);
        audio.startMusic(-1);
    }

    public void resume() {
        running = true;
        thread = new Thread(this);
        thread.start();
    }

    public void pause() {
        running = false;
        audio.stopMusic();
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
                    drawScene(c);
                    holder.unlockCanvasAndPost(c);
                }
            }
        }
    }

    private void buildTrack(int w, int h) {
        tiles.clear();
        float cx = w * 0.5f;
        float cy = h * 0.42f;
        if (trackId == 0) {
            // PONZA: 6 straight + 4 U-turn + 6 straight + 4 U-turn = 20 tiles
            float rx = w * 0.34f, ry = h * 0.21f;
            for (int i = 0; i < 6; i++) tiles.add(new PointF(cx - rx * 0.65f + i * (rx * 1.3f / 5f), cy + ry));
            for (int i = 0; i < 4; i++) {
                double a = Math.PI * 0.5 - (i + 1) * (Math.PI / 5.0);
                tiles.add(new PointF(cx + rx * 0.65f + (float) Math.cos(a) * ry * 0.9f, cy + (float) Math.sin(a) * ry));
            }
            for (int i = 0; i < 6; i++) tiles.add(new PointF(cx + rx * 0.65f - i * (rx * 1.3f / 5f), cy - ry));
            for (int i = 0; i < 4; i++) {
                double a = -Math.PI * 0.5 - (i + 1) * (Math.PI / 5.0);
                tiles.add(new PointF(cx - rx * 0.65f + (float) Math.cos(a) * ry * 0.9f, cy + (float) Math.sin(a) * ry));
            }
        } else if (trackId == 1) {
            // GOLDSTONE: figure-8 sharing center tile (26 tiles)
            float r = Math.min(w, h) * 0.20f;
            int n = 13;
            for (int i = 0; i < n; i++) {
                double a = (i / (double) n) * Math.PI * 2.0 - Math.PI * 0.5;
                tiles.add(new PointF(cx - r * 1.18f + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r));
            }
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 0.5 - (i / (double) n) * Math.PI * 2.0;
                tiles.add(new PointF(cx + r * 1.18f + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r));
            }
        } else {
            // SUORA: 36 tiles technical Monaco circuit with intersections
            int n = 36;
            for (int i = 0; i < n; i++) {
                double a = (i / (double) n) * Math.PI * 2.0;
                double shape = 1.0 + 0.25 * Math.sin(3 * a) + 0.14 * Math.cos(5 * a);
                float x = cx + (float) (Math.cos(a) * w * 0.34 * shape);
                float y = cy + (float) (Math.sin(a) * h * 0.23 * shape);
                tiles.add(new PointF(x, y));
            }
        }
    }

    private void startRace(int w, int h) {
        buildTrack(w, h);
        cars.clear();
        particles.clear();
        lastLapTriggered = false;
        activeFlag = null;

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
        rollingAnim = false;
        seagullPickTarget = false;
        lightsTimer = 3.0f;
        state = 1;
        audio.stopMusic();
        audio.startMusic(trackId);
    }

    private void spawnItems(int type, int count) {
        for (int k = 0; k < count; k++) {
            for (int tries = 0; tries < 50; tries++) {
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
        if (activeFlag != null) {
            activeFlag.timer -= dt;
            if (activeFlag.timer <= 0) activeFlag = null;
        }

        // Particles
        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle pt = particles.get(i);
            pt.x += pt.vx * dt;
            pt.y += pt.vy * dt;
            pt.life -= dt;
            if (pt.life <= 0) particles.remove(i);
        }

        if (state == 1) {
            lightsTimer -= dt;
            if (lightsTimer <= 0) {
                state = 2;
                activeFlag = new FlagBanner();
                activeFlag.label = lang == 0 ? "VIA!" : "GREEN!";
                activeFlag.color = Color.rgb(46, 204, 113);
                activeFlag.timer = 2.0f;
                audio.playStartGreen(trackId);
                showBanner(lang == 0 ? "BANDIERA VERDE! VAI!" : "GREEN FLAG! GO!");
            }
            return;
        }

        if (state == 3) {
            if (rng.nextFloat() < 0.35f) {
                Particle pt = new Particle();
                pt.x = rng.nextFloat() * getWidth();
                pt.y = -10;
                pt.vx = (rng.nextFloat() - 0.5f) * 60;
                pt.vy = 90 + rng.nextFloat() * 140;
                pt.r = 5 + rng.nextFloat() * 6;
                pt.life = 3.2f;
                pt.maxLife = 3.2f;
                pt.color = carColors[rng.nextInt(4)];
                particles.add(pt);
            }
            return;
        }

        if (state != 2) return;

        if (rollingAnim) {
            rollTimer -= dt;
            diceSpin += dt * 36f;
            if (rollTimer <= 0) {
                rollingAnim = false;
                Car c = cars.get(turn);
                int steps = turboArmed ? diceValue * 2 : diceValue;
                if (turboArmed) {
                    c.turboReady = false;
                    c.turboCharge = 0;
                }
                audio.playEngine(trackId, turboArmed);
                turboArmed = false;
                moving = true;
                moveStepsLeft = steps;
                stepTimer = 0.5f;
            }
        }

        Car current = cars.get(turn);

        if (!current.human && !moving && !rollingAnim && !seagullPickTarget) {
            stepTimer += dt;
            if (stepTimer > 0.8f) {
                stepTimer = 0f;
                if (current.turboReady && rng.nextFloat() < 0.35f) turboArmed = true;
                beginDiceRoll();
            }
        }

        if (moving) {
            stepTimer += dt;
            if (stepTimer >= 0.5f) {
                stepTimer = 0f;
                int prevTile = current.tile;
                stepCar(current, 1);
                moveStepsLeft--;

                // Exhaust smoke
                spawnSmoke(current.x, current.y, Color.argb(180, 220, 220, 220), 2);

                // Overtake horn check
                for (Car other : cars) {
                    if (other.id != current.id && other.tile == prevTile && moveStepsLeft > 0) {
                        audio.playHorn();
                        break;
                    }
                }

                // Pass-over seagull check
                for (Item it : items) {
                    if (it.type == 1 && it.tile == current.tile && !it.flying) {
                        audio.playSeagullTakeoff();
                        activeSeagull = it;
                        it.flying = true;
                        it.flightTimer = 1.0f;
                        if (current.human) {
                            seagullPickTarget = true;
                            moving = false;
                            showBanner(lang == 0 ? "GABBIANO! TOCCA UN'AUTO!" : "SEAGULL! TAP A CAR!");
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

        // Seagull flight interpolation
        for (Item it : items) {
            if (it.type == 1 && it.flying) {
                it.flightTimer -= dt;
                it.x += (it.targetX - it.x) * Math.min(1f, dt * 3f);
                it.y += (it.targetY - it.y) * Math.min(1f, dt * 3f);
                if (it.flightTimer <= 0) it.flying = false;
            }
        }

        // Smooth car interpolation & spin
        for (int i = 0; i < cars.size(); i++) {
            Car c = cars.get(i);
            PointF pt = tiles.get(c.tile);
            float ox = (i % 2 == 0 ? -12 : 12);
            float oy = (i < 2 ? -9 : 9);
            float dx = (pt.x + ox) - c.x;
            float dy = (pt.y + oy) - c.y;
            if (Math.hypot(dx, dy) > 2f) c.heading = (float) Math.toDegrees(Math.atan2(dy, dx));
            c.x += dx * Math.min(1f, dt * 11f);
            c.y += dy * Math.min(1f, dt * 11f);
            c.wheelPhase += dt * (moving ? 22f : 2f);

            if (c.spinTimer > 0) {
                c.spinTimer -= dt;
                c.spinAngle += dt * 720f;
                spawnSmoke(c.x, c.y, Color.argb(200, 255, 255, 255), 1);
            } else {
                c.spinAngle = 0f;
            }
            if (c.brakeSmokeTimer > 0) {
                c.brakeSmokeTimer--;
                spawnSmoke(c.x, c.y, Color.argb(210, 240, 240, 240), 1);
            }
        }
    }

    private void spawnSmoke(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            Particle pt = new Particle();
            pt.x = x + (rng.nextFloat() - 0.5f) * 14;
            pt.y = y + (rng.nextFloat() - 0.5f) * 14;
            pt.vx = (rng.nextFloat() - 0.5f) * 35;
            pt.vy = -15 - rng.nextFloat() * 25;
            pt.r = 5 + rng.nextFloat() * 6;
            pt.life = 0.65f;
            pt.maxLife = 0.65f;
            pt.color = color;
            particles.add(pt);
        }
    }

    private void beginDiceRoll() {
        if (moving || rollingAnim || seagullPickTarget) return;
        diceValue = 1 + rng.nextInt(6);
        rollingAnim = true;
        rollTimer = 0.55f;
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
            if (!lastLapTriggered && c.lap == maxLaps - 1) {
                lastLapTriggered = true;
                activeFlag = new FlagBanner();
                activeFlag.label = lang == 0 ? "ULTIMO GIRO!" : "FINAL LAP!";
                activeFlag.color = Color.rgb(255, 193, 7);
                activeFlag.timer = 3.0f;
                audio.playLastLapAirhorn();
            }
            if (c.lap >= maxLaps) {
                c.finished = true;
                state = 3;
                audio.stopMusic();
                audio.startMusic(3);
            }
        }
    }

    private void resolveLanding(Car c) {
        for (int i = items.size() - 1; i >= 0; i--) {
            Item it = items.get(i);
            if (it.tile != c.tile) continue;
            if (it.type == 2) {
                c.turboReady = true;
                c.turboCharge = 3;
                audio.playGasDing();
                items.remove(i);
                showBanner(lang == 0 ? "TANICA! TURBO CARICO!" : "GAS CAN! TURBO FULL!");
            } else if (it.type == 0) {
                audio.playOilSpin();
                items.remove(i);
                activeFlag = new FlagBanner();
                activeFlag.label = lang == 0 ? "INCIDENTE!" : "CRASH!";
                activeFlag.color = Color.rgb(231, 76, 60);
                activeFlag.timer = 2.0f;
                int dir = rng.nextBoolean() ? 1 : -1;
                c.spinTimer = 1.4f;
                for (int s = 0; s < 4; s++) stepCar(c, dir);
                showBanner(lang == 0 ? "OLIO! TESTACODA 4 CASELLE!" : "OIL! SPIN OUT 4 TILES!");
                for (Car other : cars) {
                    if (other.id != c.id && other.tile == c.tile) {
                        other.spinTimer = 1.1f;
                        int od = rng.nextBoolean() ? 1 : -1;
                        stepCar(other, od);
                        stepCar(other, od);
                    }
                }
            }
        }
    }

    private void hitCarBySeagull(Car target) {
        audio.playSeagullHit();
        target.brakeSmokeTimer = 16;
        stepCar(target, -1);
        stepCar(target, -1);
        if (activeSeagull != null) {
            int nextTile = 1 + rng.nextInt(Math.max(1, tiles.size() - 1));
            PointF pt = tiles.get(nextTile);
            activeSeagull.tile = nextTile;
            activeSeagull.targetX = pt.x;
            activeSeagull.targetY = pt.y;
            activeSeagull.flightTimer = 2.0f;
            activeSeagull = null;
        }
        seagullPickTarget = false;
        showBanner(lang == 0 ? "COLPITO! -2 CASELLE" : "HIT! -2 TILES");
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
        bannerTimer = 2.2f;
    }

    private void drawScene(Canvas c) {
        int w = c.getWidth(), h = c.getHeight();
        if (state == 0) drawMenu(c, w, h);
        else if (state == 3) drawPodium(c, w, h);
        else drawRace(c, w, h);
        if (showHelp) drawHelp(c, w, h);
    }

    private void drawMenu(Canvas c, int w, int h) {
        // Amiga 1200 copper bars background
        LinearGradient bg = new LinearGradient(0, 0, 0, h,
            new int[]{Color.rgb(16, 22, 64), Color.rgb(38, 60, 148), Color.rgb(12, 16, 48)},
            null, Shader.TileMode.CLAMP);
        p.setShader(bg);
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);

        for (int i = 0; i < 12; i++) {
            float y = (i * h / 12f + time * 18) % h;
            p.setColor(Color.argb(45, 255, 200, 40));
            c.drawRect(0, y, w, y + 6, p);
        }

        // Title with rotating die instead of O
        float ty = h * 0.14f;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(h * 0.095f);
        drawOutlinedText(c, "R   LLING RACING", w * 0.5f, ty, Color.rgb(255, 224, 30), Color.rgb(150, 20, 20), 6);

        // Rotating die at O position
        c.save();
        c.translate(w * 0.258f, ty - h * 0.032f);
        c.rotate((float) Math.sin(time * 4.0) * 28f);
        p.setColor(Color.WHITE);
        c.drawRoundRect(new RectF(-24, -24, 24, 24), 8, 8, p);
        p.setColor(Color.BLACK);
        c.drawCircle(0, 0, 5, p);
        c.drawCircle(-11, -11, 4, p);
        c.drawCircle(11, 11, 4, p);
        c.restore();

        // Track buttons
        String[] tNames = {"PONZA", "GOLDSTONE", "SUORA"};
        for (int i = 0; i < 3; i++) {
            float bx = w * 0.12f + i * w * 0.265f;
            trackBtns[i].set(bx, h * 0.21f, bx + w * 0.235f, h * 0.31f);
            drawAmigaButton(c, trackBtns[i], tNames[i], trackId == i ? Color.rgb(255, 145, 0) : Color.rgb(52, 66, 128), h * 0.036f);
        }

        // Humans (0..4)
        for (int i = 0; i <= 4; i++) {
            float bx = w * 0.12f + i * w * 0.156f;
            humanBtns[i].set(bx, h * 0.34f, bx + w * 0.132f, h * 0.43f);
            String lbl = i + (lang == 0 ? " UMANI" : " HUM");
            drawAmigaButton(c, humanBtns[i], lbl, humanCount == i ? Color.rgb(46, 160, 67) : Color.rgb(52, 66, 128), h * 0.028f);
        }

        // Player name editors (tap to edit)
        for (int i = 0; i < 4; i++) {
            float bx = w * 0.12f + i * w * 0.195f;
            nameBtns[i].set(bx, h * 0.46f, bx + w * 0.175f, h * 0.54f);
            drawAmigaButton(c, nameBtns[i], names[i], carColors[i], h * 0.026f);
        }

        // Laps (1..3)
        for (int i = 0; i < 3; i++) {
            float bx = w * 0.20f + i * w * 0.21f;
            lapBtns[i].set(bx, h * 0.57f, bx + w * 0.18f, h * 0.66f);
            drawAmigaButton(c, lapBtns[i], (i + 1) + (lang == 0 ? " GIRI" : " LAPS"), maxLaps == i + 1 ? Color.rgb(30, 136, 229) : Color.rgb(52, 66, 128), h * 0.032f);
        }

        // Play
        btnStart.set(w * 0.30f, h * 0.69f, w * 0.70f, h * 0.81f);
        drawAmigaButton(c, btnStart, lang == 0 ? "CORSA!" : "RACE!", Color.rgb(211, 47, 47), h * 0.052f);

        // Footer controls
        btnHelp.set(w * 0.06f, h * 0.84f, w * 0.32f, h * 0.94f);
        drawAmigaButton(c, btnHelp, lang == 0 ? "COME SI GIOCA" : "HOW TO PLAY", Color.rgb(74, 85, 136), h * 0.03f);

        btnLang.set(w * 0.37f, h * 0.84f, w * 0.63f, h * 0.94f);
        drawAmigaButton(c, btnLang, lang == 0 ? "ITA / ENG" : "ENG / ITA", Color.rgb(74, 85, 136), h * 0.03f);

        btnMusic.set(w * 0.68f, h * 0.84f, w * 0.94f, h * 0.94f);
        drawAmigaButton(c, btnMusic, audio.isEnabled() ? "MUSICA: ON" : "MUSIC: OFF", audio.isEnabled() ? Color.rgb(0, 150, 136) : Color.DKGRAY, h * 0.03f);
    }

    private void drawRace(Canvas c, int w, int h) {
        // Track background
        if (trackId == 0) c.drawColor(Color.rgb(112, 168, 58));      // Ponza country grass
        else if (trackId == 1) c.drawColor(Color.rgb(42, 128, 52));  // Goldstone English lawn
        else c.drawColor(Color.rgb(4, 108, 176));                    // Suora Monaco sea

        // Track-themed decorations & billboards
        drawEnvironment(c, w, h);

        // Road ribbon
        if (tiles.size() > 2) {
            Path road = new Path();
            road.moveTo(tiles.get(0).x, tiles.get(0).y);
            for (int i = 1; i < tiles.size(); i++) road.lineTo(tiles.get(i).x, tiles.get(i).y);
            road.close();
            strokeP.setColor(Color.argb(95, 0, 0, 0));
            strokeP.setStrokeWidth(56);
            c.drawPath(road, strokeP);

            strokeP.setColor(trackId == 1 ? Color.rgb(92, 96, 104) : Color.rgb(66, 70, 78));
            strokeP.setStrokeWidth(48);
            c.drawPath(road, strokeP);
        }

        // Tiles + start/finish line
        for (int i = 0; i < tiles.size(); i++) {
            PointF pt = tiles.get(i);
            p.setColor(i == 0 ? Color.rgb(255, 235, 59) : Color.argb(120, 255, 255, 255));
            c.drawCircle(pt.x, pt.y, i == 0 ? 15 : 5, p);
        }

        // Traffic light tower near start
        PointF s0 = tiles.get(0);
        p.setColor(trackId == 0 ? Color.rgb(121, 85, 72) : Color.rgb(60, 65, 75));
        c.drawRect(s0.x - 10, s0.y - 68, s0.x + 10, s0.y - 18, p);
        int lightColor = state == 1 ? Color.RED : Color.rgb(46, 204, 113);
        p.setColor(lightColor);
        c.drawCircle(s0.x, s0.y - 52, 8, p);

        // Items with drop shadows
        for (Item it : items) {
            float ix = it.flying ? it.x : tiles.get(it.tile).x;
            float iy = it.flying ? it.y : tiles.get(it.tile).y;
            p.setColor(Color.argb(90, 0, 0, 0));
            c.drawOval(new RectF(ix - 12, iy + 4, ix + 12, iy + 13), p);
            if (it.type == 0) {
                // Oil slick with white highlights
                p.setColor(Color.rgb(18, 18, 22));
                c.drawOval(new RectF(ix - 16, iy - 9, ix + 16, iy + 9), p);
                p.setColor(Color.WHITE);
                c.drawOval(new RectF(ix - 8, iy - 5, ix + 2, iy - 1), p);
            } else if (it.type == 1) {
                // Seagull with flapping wings
                float flap = (float) Math.sin(time * (it.flying ? 26f : 5f)) * 12f;
                p.setColor(Color.WHITE);
                c.drawOval(new RectF(ix - 9, iy - 9, ix + 9, iy + 5), p);
                p.setColor(Color.rgb(255, 160, 0));
                c.drawCircle(ix + 9, iy - 3, 3, p);
                strokeP.setColor(Color.WHITE);
                strokeP.setStrokeWidth(4);
                c.drawLine(ix - 4, iy - 4, ix - 16, iy - 4 + flap, strokeP);
                c.drawLine(ix + 4, iy - 4, ix + 16, iy - 4 + flap, strokeP);
            } else {
                // Blue gas can
                p.setColor(Color.rgb(0, 176, 255));
                c.drawRoundRect(new RectF(ix - 9, iy - 14, ix + 9, iy + 9), 3, 3, p);
                p.setColor(Color.YELLOW);
                c.drawRect(ix - 4, iy - 18, ix + 4, iy - 13, p);
            }
        }

        // Cars with drop shadow, wheels, and track-specific body style
        for (Car car : cars) {
            c.save();
            c.translate(car.x, car.y);
            c.rotate(car.heading + car.spinAngle);

            // Shadow
            p.setColor(Color.argb(115, 0, 0, 0));
            c.drawRoundRect(new RectF(-18, -7, 22, 15), 6, 6, p);

            // Wheels
            p.setColor(Color.rgb(22, 22, 26));
            c.drawRect(-14, -14, -6, -9, p);
            c.drawRect(6, -14, 14, -9, p);
            c.drawRect(-14, 9, -6, 14, p);
            c.drawRect(6, 9, 14, 14, p);

            // Body
            p.setColor(car.color);
            if (trackId == 2) {
                // F1 wedge
                Path f1 = new Path();
                f1.moveTo(22, 0);
                f1.lineTo(-16, -11);
                f1.lineTo(-16, 11);
                f1.close();
                c.drawPath(f1, p);
            } else {
                c.drawRoundRect(new RectF(-19, -10, 19, 10), 6, 6, p);
            }
            strokeP.setColor(Color.BLACK);
            strokeP.setStrokeWidth(2.5f);
            c.drawRoundRect(new RectF(-19, -10, 19, 10), 6, 6, strokeP);

            // Car number
            p.setColor(Color.WHITE);
            p.setTextSize(13);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.valueOf(car.id + 1), 0, 4, p);
            c.restore();
        }

        // Particles (smoke, confetti)
        for (Particle pt : particles) {
            p.setColor(pt.color);
            c.drawCircle(pt.x, pt.y, pt.r, p);
        }

        // Race flag banner
        if (activeFlag != null) {
            RectF fr = new RectF(w * 0.30f, h * 0.03f, w * 0.70f, h * 0.13f);
            drawAmigaButton(c, fr, activeFlag.label, activeFlag.color, h * 0.042f);
        } else if (bannerTimer > 0) {
            RectF br = new RectF(w * 0.22f, h * 0.03f, w * 0.78f, h * 0.13f);
            drawAmigaButton(c, br, bannerText, Color.rgb(30, 36, 56), h * 0.038f);
        }

        // Bottom HUD panel
        p.setColor(Color.rgb(20, 24, 38));
        c.drawRect(0, h * 0.80f, w, h, p);
        p.setColor(Color.rgb(255, 200, 40));
        c.drawRect(0, h * 0.80f, w, h * 0.808f, p);

        Car cur = cars.get(turn);
        p.setColor(cur.color);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(h * 0.043f);
        c.drawText(cur.name + "  " + (lang == 0 ? "GIRO " : "LAP ") + (cur.lap + 1) + "/" + maxLaps, w * 0.025f, h * 0.91f, p);

        // 3 turbo dots
        for (int i = 0; i < 3; i++) {
            p.setColor(i < cur.turboCharge ? Color.rgb(244, 67, 54) : Color.rgb(90, 95, 110));
            c.drawCircle(w * 0.43f + i * w * 0.038f, h * 0.90f, h * 0.024f, p);
        }

        // Turbo button
        btnTurbo.set(w * 0.55f, h * 0.83f, w * 0.70f, h * 0.97f);
        int tCol = !cur.turboReady ? Color.rgb(110, 115, 125) : (turboArmed ? Color.rgb(0, 229, 255) : Color.rgb(2, 136, 209));
        drawAmigaButton(c, btnTurbo, "TURBO", tCol, h * 0.034f);

        // Dice box
        c.save();
        c.translate(w * 0.77f, h * 0.90f);
        c.rotate(rollingAnim ? diceSpin : 0f);
        p.setColor(Color.WHITE);
        c.drawRoundRect(new RectF(-28, -28, 28, 28), 8, 8, p);
        p.setColor(Color.BLACK);
        p.setTextSize(34);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(String.valueOf(diceValue), 0, 12, p);
        c.restore();

        // Roll button
        btnRoll.set(w * 0.84f, h * 0.83f, w * 0.98f, h * 0.97f);
        drawAmigaButton(c, btnRoll, lang == 0 ? "VAI!" : "GO!", Color.rgb(211, 47, 47), h * 0.044f);
    }

    private void drawEnvironment(Canvas c, int w, int h) {
        // Themed billboards & crowd dots along straights
        int crowdCount = trackId == 0 ? 12 : (trackId == 1 ? 26 : 44);
        for (int i = 0; i < crowdCount; i++) {
            float x = w * 0.14f + (i / (float) crowdCount) * w * 0.72f;
            float y = h * 0.15f + (float) Math.sin(time * 6f + i) * 4f;
            p.setColor(carColors[i % 4]);
            c.drawCircle(x, y, 5, p);
        }
        String bill = trackId == 0 ? "FAGIOLI & MANGIME" : (trackId == 1 ? "TE' ALLA MENTA" : "OROLOGI & MOTORI");
        RectF br = new RectF(w * 0.34f, h * 0.175f, w * 0.66f, h * 0.225f);
        p.setColor(Color.rgb(250, 235, 190));
        c.drawRoundRect(br, 6, 6, p);
        p.setColor(Color.BLACK);
        p.setTextSize(h * 0.025f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(bill, br.centerX(), br.centerY() + h * 0.008f, p);
    }

    private void drawPodium(Canvas c, int w, int h) {
        c.drawColor(Color.rgb(24, 28, 62));
        for (Particle pt : particles) {
            p.setColor(pt.color);
            c.drawRect(pt.x, pt.y, pt.x + pt.r, pt.y + pt.r * 0.7f, p);
        }
        List<Car> ranked = new ArrayList<>(cars);
        Collections.sort(ranked, Comparator.comparingInt((Car a) -> a.totalProgress).reversed());

        String winMsg = ranked.get(0).name + (lang == 0 ? " VINCE!" : " WINS!");
        drawOutlinedText(c, winMsg, w * 0.5f, h * 0.16f, Color.rgb(255, 224, 40), Color.BLACK, 5);

        float[] px = {w * 0.5f, w * 0.27f, w * 0.73f};
        float[] ph = {h * 0.36f, h * 0.25f, h * 0.19f};
        for (int i = 0; i < 3; i++) {
            Car rc = ranked.get(i);
            p.setColor(Color.rgb(180, 185, 200));
            c.drawRect(px[i] - w * 0.10f, h * 0.76f - ph[i], px[i] + w * 0.10f, h * 0.76f, p);

            // Driver & helmet
            p.setColor(rc.color);
            c.drawCircle(px[i], h * 0.76f - ph[i] - 26, 18, p);
            if (i == 0) {
                // Trophy cup
                p.setColor(Color.rgb(255, 215, 0));
                c.drawRect(px[i] - 10, h * 0.76f - ph[i] - 66, px[i] + 10, h * 0.76f - ph[i] - 46, p);
            } else {
                // Champagne bottle
                p.setColor(Color.rgb(120, 200, 90));
                c.drawRect(px[i] + 22, h * 0.76f - ph[i] - 44, px[i] + 32, h * 0.76f - ph[i] - 12, p);
            }
            p.setColor(Color.WHITE);
            p.setTextSize(h * 0.036f);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText((i + 1) + ". " + rc.name, px[i], h * 0.76f - ph[i] - 74, p);
        }

        btnMenu.set(w * 0.34f, h * 0.82f, w * 0.66f, h * 0.93f);
        drawAmigaButton(c, btnMenu, lang == 0 ? "MENU PRINCIPALE" : "MAIN MENU", Color.rgb(211, 47, 47), h * 0.04f);
    }

    private void drawHelp(Canvas c, int w, int h) {
        RectF hr = new RectF(w * 0.08f, h * 0.08f, w * 0.92f, h * 0.92f);
        p.setColor(Color.argb(242, 16, 20, 44));
        c.drawRoundRect(hr, 18, 18, p);
        p.setColor(Color.rgb(255, 214, 10));
        p.setTextSize(h * 0.048f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(lang == 0 ? "COME SI GIOCA" : "HOW TO PLAY", w * 0.5f, h * 0.20f, p);
        p.setColor(Color.WHITE);
        p.setTextSize(h * 0.031f);
        c.drawText(lang == 0 ? "1. Premi VAI! per tirare il dado. TURBO raddoppia i passi (3 turni)." : "1. Tap GO! to roll. TURBO doubles steps (3 turns).", w * 0.5f, h * 0.34f, p);
        c.drawText(lang == 0 ? "2. Macchia d'olio: testacoda di 4 caselle + reazione a catena." : "2. Oil slick: spin out 4 tiles + chain crashes.", w * 0.5f, h * 0.46f, p);
        c.drawText(lang == 0 ? "3. Gabbiano: tocca un'auto avversaria per farla arretrare di 2." : "3. Seagull: tap a rival car to push it back 2 tiles.", w * 0.5f, h * 0.58f, p);
        c.drawText(lang == 0 ? "4. Tanica azzurra: ricarica istantanea del TURBO." : "4. Blue gas can: instant TURBO recharge.", w * 0.5f, h * 0.70f, p);
        c.drawText(lang == 0 ? "Tocca per chiudere" : "Tap to close", w * 0.5f, h * 0.84f, p);
    }

    private void drawAmigaButton(Canvas c, RectF r, String text, int bg, float size) {
        p.setColor(bg);
        c.drawRoundRect(r, 12, 12, p);
        strokeP.setColor(Color.WHITE);
        strokeP.setStrokeWidth(3);
        c.drawRoundRect(r, 12, 12, strokeP);
        p.setColor(Color.WHITE);
        p.setTextSize(size);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(text, r.centerX(), r.centerY() + size * 0.35f, p);
    }

    private void drawOutlinedText(Canvas c, String txt, float x, float y, int fill, int outline, float sw) {
        strokeP.setColor(outline);
        strokeP.setStrokeWidth(sw);
        c.drawText(txt, x, y, strokeP);
        p.setColor(fill);
        c.drawText(txt, x, y, p);
    }

    private void editPlayerName(int idx) {
        if (getContext() == null) return;
        post(() -> {
            AlertDialog.Builder b = new AlertDialog.Builder(getContext());
            b.setTitle(lang == 0 ? "Nome pilota " + (idx + 1) : "Driver name " + (idx + 1));
            final EditText input = new EditText(getContext());
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            input.setText(names[idx]);
            b.setView(input);
            b.setPositiveButton("OK", (d, w) -> {
                String v = input.getText().toString().trim();
                if (!v.isEmpty()) names[idx] = v.toUpperCase();
            });
            b.setNegativeButton(lang == 0 ? "Annulla" : "Cancel", null);
            b.show();
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_DOWN) return true;
        float x = e.getX(), y = e.getY();
        if (showHelp) { showHelp = false; return true; }

        if (state == 0) {
            for (int i = 0; i < 3; i++) if (trackBtns[i].contains(x, y)) trackId = i;
            for (int i = 0; i <= 4; i++) if (humanBtns[i].contains(x, y)) humanCount = i;
            for (int i = 0; i < 4; i++) if (nameBtns[i].contains(x, y)) { editPlayerName(i); return true; }
            for (int i = 0; i < 3; i++) if (lapBtns[i].contains(x, y)) maxLaps = i + 1;
            if (btnStart.contains(x, y)) startRace(getWidth(), getHeight());
            if (btnHelp.contains(x, y)) showHelp = true;
            if (btnLang.contains(x, y)) lang = 1 - lang;
            if (btnMusic.contains(x, y)) {
                audio.setEnabled(!audio.isEnabled());
                if (audio.isEnabled()) audio.startMusic(-1);
            }
        } else if (state == 2) {
            if (seagullPickTarget) {
                for (Car car : cars) {
                    if (car.id != turn && Math.hypot(x - car.x, y - car.y) < 56) {
                        hitCarBySeagull(car);
                        nextTurn();
                        return true;
                    }
                }
            }
            Car cur = cars.get(turn);
            if (cur.human && !moving && !rollingAnim) {
                if (btnTurbo.contains(x, y) && cur.turboReady) turboArmed = !turboArmed;
                if (btnRoll.contains(x, y)) beginDiceRoll();
            }
        } else if (state == 3) {
            if (btnMenu.contains(x, y)) {
                state = 0;
                audio.stopMusic();
                audio.startMusic(-1);
            }
        }
        return true;
    }
}
