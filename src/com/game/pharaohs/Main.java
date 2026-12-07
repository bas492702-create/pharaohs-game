package com.game.pharaohs;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Random;

public class Main extends Activity {

    private GameView gameView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        gameView = new GameView(this);
        setContentView(gameView);
    }

    @Override
    protected void onResume() {
        super.onResume();
        gameView.resume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        gameView.pause();
    }

    static class GameView extends SurfaceView implements Runnable, SurfaceHolder.Callback {

        private Thread gameThread;
        private volatile boolean playing;
        private SurfaceHolder holder;
        private Canvas canvas;
        private Paint paint;
        private Handler handler = new Handler(Looper.getMainLooper());

        // Game objects
        private Player player;
        private ArrayList<Obstacle> obstacles;
        private ArrayList<Coin> coins;
        private ArrayList<BackgroundElement> bgElements;
        private ArrayList<Particle> particles;

        // Game state
        private int score;
        private int highScore;
        private int gameSpeed;
        private int spawnTimer;
        private int coinSpawnTimer;
        private boolean gameOver;
        private long lastFrameTime;

        // Screen dimensions
        private int screenWidth;
        private int screenHeight;

        // Assets
        private Bitmap playerImg1, playerImg2, playerImg3;
        private Bitmap obstacleImg1, obstacleImg2;
        private Bitmap coinImg;
        private Bitmap bgSand, bgPyramid, bgSun, bgCloud;
        private Bitmap btnRestart;

        // Audio
        private MediaPlayer jumpSound, coinSound, hitSound, bgMusic;
        private Context context;

        // Animation
        private int playerAnimFrame;
        private long animTimer;

        // Constants
        private static final int GROUND_Y_OFFSET = 120;
        private static final int PLAYER_WIDTH = 100;
        private static final int PLAYER_HEIGHT = 120;
        private static final int OBSTACLE_WIDTH = 80;
        private static final int OBSTACLE_HEIGHT = 100;
        private static final int COIN_SIZE = 50;

        public GameView(Context context) {
            super(context);
            this.context = context;
            holder = getHolder();
            holder.addCallback(this);
            paint = new Paint();
            paint.setAntiAlias(true);
            setFocusable(true);
            loadHighScore();
        }

        private void loadHighScore() {
            SharedPreferences prefs = context.getSharedPreferences("PharaohsGame", Context.MODE_PRIVATE);
            highScore = prefs.getInt("highScore", 0);
        }

        private void saveHighScore() {
            SharedPreferences prefs = context.getSharedPreferences("PharaohsGame", Context.MODE_PRIVATE);
            prefs.edit().putInt("highScore", highScore).apply();
        }

        @Override
        public void surfaceCreated(SurfaceHolder holder) {
            initGame();
            resume();
        }

        @Override
        public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            screenWidth = width;
            screenHeight = height;
        }

        @Override
        public void surfaceDestroyed(SurfaceHolder holder) {
            pause();
        }

        private void initGame() {
            // Create simple procedural graphics since we don't have asset files
            createProceduralGraphics();

            // Init audio
            initAudio();

            // Game objects
            int groundY = screenHeight - GROUND_Y_OFFSET;
            player = new Player(150, groundY - PLAYER_HEIGHT);
            obstacles = new ArrayList<>();
            coins = new ArrayList<>();
            bgElements = new ArrayList<>();
            particles = new ArrayList<>();

            // Background elements
            Random rand = new Random();
            for (int i = 0; i < 5; i++) {
                bgElements.add(new BackgroundElement(
                        rand.nextInt(screenWidth),
                        rand.nextInt(screenHeight / 2),
                        rand.nextInt(3)
                ));
            }

            // Game state
            score = 0;
            gameSpeed = 12;
            spawnTimer = 0;
            coinSpawnTimer = 0;
            gameOver = false;
            lastFrameTime = System.currentTimeMillis();
            playerAnimFrame = 0;
            animTimer = 0;
        }

        private void createProceduralGraphics() {
            // Player - Pharaoh running animation frames
            playerImg1 = createPharaohBitmap(1);
            playerImg2 = createPharaohBitmap(2);
            playerImg3 = createPharaohBitmap(3);

            // Obstacles - cactus and stone
            obstacleImg1 = createObstacleBitmap(1);
            obstacleImg2 = createObstacleBitmap(2);

            // Coin - gold coin with ankh
            coinImg = createCoinBitmap();

            // Background
            bgSand = createSandBitmap();
            bgPyramid = createPyramidBitmap();
            bgSun = createSunBitmap();
            bgCloud = createCloudBitmap();

            // Restart button
            btnRestart = createButtonBitmap("إعادة", 200, 80);
        }

        private Bitmap createPharaohBitmap(int frame) {
            Bitmap bmp = Bitmap.createBitmap(PLAYER_WIDTH, PLAYER_HEIGHT, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint();
            p.setAntiAlias(true);

            int centerX = PLAYER_WIDTH / 2;
            int baseY = PLAYER_HEIGHT - 20;

            // Body
            p.setColor(Color.rgb(210, 170, 120));
            c.drawRect(centerX - 25, baseY - 70, centerX + 25, baseY, p);

            // Kilt
            p.setColor(Color.rgb(255, 215, 0));
            c.drawRect(centerX - 30, baseY - 30, centerX + 30, baseY, p);
            // Kilt stripes
            p.setColor(Color.rgb(200, 160, 0));
            for (int i = 0; i < 3; i++) {
                c.drawRect(centerX - 30, baseY - 30 + i * 10, centerX + 30, baseY - 25 + i * 10, p);
            }

            // Head
            p.setColor(Color.rgb(210, 170, 120));
            c.drawCircle(centerX, baseY - 95, 22, p);

            // Nemes headdress
            p.setColor(Color.rgb(255, 215, 0));
            c.drawRect(centerX - 28, baseY - 115, centerX + 28, baseY - 75, p);
            // Blue stripes on nemes
            p.setColor(Color.rgb(0, 50, 150));
            for (int i = 0; i < 4; i++) {
                c.drawRect(centerX - 28, baseY - 115 + i * 10, centerX + 28, baseY - 110 + i * 10, p);
            }
            // Cobra on forehead
            p.setColor(Color.rgb(200, 180, 0));
            c.drawCircle(centerX, baseY - 108, 6, p);
            p.setColor(Color.BLACK);
            c.drawCircle(centerX, baseY - 108, 3, p);

            // Eyes
            p.setColor(Color.WHITE);
            c.drawCircle(centerX - 8, baseY - 98, 5, p);
            c.drawCircle(centerX + 8, baseY - 98, 5, p);
            p.setColor(Color.BLACK);
            c.drawCircle(centerX - 8, baseY - 98, 2, p);
            c.drawCircle(centerX + 8, baseY - 98, 2, p);

            // Arms animation
            int armOffset = (frame == 2) ? 15 : (frame == 3) ? -15 : 0;
            int legOffset = (frame == 2) ? 15 : (frame == 3) ? -15 : 0;

            // Arms
            p.setColor(Color.rgb(210, 170, 120));
            c.drawRect(centerX - 40, baseY - 65 + armOffset, centerX - 25, baseY - 30 + armOffset, p);
            c.drawRect(centerX + 25, baseY - 65 - armOffset, centerX + 40, baseY - 30 - armOffset, p);

            // Legs
            c.drawRect(centerX - 15, baseY + legOffset, centerX - 5, baseY + 30 + legOffset, p);
            c.drawRect(centerX + 5, baseY - legOffset, centerX + 15, baseY + 30 - legOffset, p);

            // Feet
            p.setColor(Color.rgb(180, 140, 90));
            c.drawRect(centerX - 18, baseY + 28 + legOffset, centerX - 2, baseY + 35 + legOffset, p);
            c.drawRect(centerX + 2, baseY + 28 - legOffset, centerX + 18, baseY + 35 - legOffset, p);

            // Staff in hand (frame 1)
            if (frame == 1) {
                p.setColor(Color.rgb(139, 69, 19));
                c.drawRect(centerX + 40, baseY - 80, centerX + 45, baseY - 30, p);
                p.setColor(Color.rgb(255, 215, 0));
                c.drawCircle(centerX + 42, baseY - 80, 8, p);
            }

            return bmp;
        }

        private Bitmap createObstacleBitmap(int type) {
            Bitmap bmp = Bitmap.createBitmap(OBSTACLE_WIDTH, OBSTACLE_HEIGHT, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint();
            p.setAntiAlias(true);

            if (type == 1) {
                // Tall cactus
                p.setColor(Color.rgb(34, 139, 34));
                c.drawRect(35, 10, 45, OBSTACLE_HEIGHT - 10, p);
                // Arms
                c.drawRect(10, 30, 60, 40, p);
                c.drawRect(15, 60, 55, 70, p);
                // Spikes
                p.setColor(Color.rgb(0, 100, 0));
                for (int y = 15; y < OBSTACLE_HEIGHT; y += 15) {
                    c.drawLine(35, y, 30, y - 5, p);
                    c.drawLine(45, y, 50, y - 5, p);
                }
            } else {
                // Stone pillar with hieroglyphs
                p.setColor(Color.rgb(120, 120, 120));
                c.drawRect(10, 0, 70, OBSTACLE_HEIGHT, p);
                // Highlights
                p.setColor(Color.rgb(160, 160, 160));
                c.drawRect(10, 0, 20, OBSTACLE_HEIGHT, p);
                p.setColor(Color.rgb(80, 80, 80));
                c.drawRect(60, 0, 70, OBSTACLE_HEIGHT, p);
                // Hieroglyphs
                p.setColor(Color.rgb(60, 60, 60));
                c.drawRect(20, 20, 30, 30, p);
                c.drawRect(35, 20, 55, 30, p);
                c.drawRect(20, 40, 50, 50, p);
                c.drawCircle(40, 70, 8, p);
                c.drawRect(30, 85, 50, 95, p);
            }
            return bmp;
        }

        private Bitmap createCoinBitmap() {
            Bitmap bmp = Bitmap.createBitmap(COIN_SIZE, COIN_SIZE, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint();
            p.setAntiAlias(true);

            // Gold circle
            p.setColor(Color.rgb(255, 215, 0));
            c.drawCircle(COIN_SIZE / 2, COIN_SIZE / 2, COIN_SIZE / 2 - 2, p);
            // Inner shine
            p.setColor(Color.rgb(255, 240, 180));
            c.drawCircle(COIN_SIZE / 2 - 5, COIN_SIZE / 2 - 5, COIN_SIZE / 3, p);
            // Ankh symbol
            p.setColor(Color.rgb(200, 160, 0));
            p.setStrokeWidth(4);
            p.setStyle(Paint.Style.STROKE);
            int cx = COIN_SIZE / 2;
            int cy = COIN_SIZE / 2;
            c.drawCircle(cx, cy - 8, 10, p);
            c.drawLine(cx, cy + 2, cx, cy + 18, p);
            c.drawLine(cx - 12, cy + 6, cx + 12, cy + 6, p);
            return bmp;
        }

        private Bitmap createSandBitmap() {
            int w = screenWidth > 0 ? screenWidth : 800;
            Bitmap bmp = Bitmap.createBitmap(w, 120, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint();
            Random rand = new Random(42);

            // Base sand
            p.setColor(Color.rgb(238, 203, 145));
            c.drawRect(0, 0, bmp.getWidth(), bmp.getHeight(), p);

            // Dunes
            p.setColor(Color.rgb(220, 180, 120));
            for (int i = 0; i < 10; i++) {
                int x = rand.nextInt(bmp.getWidth());
                int y = rand.nextInt(60) + 30;
                int w2 = rand.nextInt(100) + 50;
                c.drawOval(x, y, x + w2, y + 40, p);
            }

            // Sand texture dots
            p.setColor(Color.rgb(210, 170, 110));
            for (int i = 0; i < 200; i++) {
                c.drawCircle(rand.nextInt(bmp.getWidth()), rand.nextInt(bmp.getHeight()), rand.nextInt(2) + 1, p);
            }
            return bmp;
        }

        private Bitmap createPyramidBitmap() {
            Bitmap bmp = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint();
            p.setAntiAlias(true);

            // Main pyramid
            android.graphics.Path path = new android.graphics.Path();
            path.moveTo(150, 10);
            path.lineTo(20, 190);
            path.lineTo(280, 190);
            path.close();
            p.setColor(Color.rgb(210, 180, 120));
            c.drawPath(path, p);

            // Highlight side
            path = new android.graphics.Path();
            path.moveTo(150, 10);
            path.lineTo(20, 190);
            path.lineTo(150, 190);
            path.close();
            p.setColor(Color.rgb(230, 200, 140));
            c.drawPath(path, p);

            // Shadow side
            path = new android.graphics.Path();
            path.moveTo(150, 10);
            path.lineTo(150, 190);
            path.lineTo(280, 190);
            path.close();
            p.setColor(Color.rgb(180, 150, 90));
            c.drawPath(path, p);

            // Blocks lines
            p.setColor(Color.rgb(190, 160, 100));
            p.setStrokeWidth(2);
            for (int y = 30; y < 180; y += 20) {
                float leftX = 20 + (130 * (190 - y) / 180);
                float rightX = 280 - (130 * (190 - y) / 180);
                c.drawLine(leftX, y, rightX, y, p);
            }

            // Entrance
            p.setColor(Color.rgb(40, 30, 20));
            c.drawRect(135, 150, 165, 190, p);

            return bmp;
        }

        private Bitmap createSunBitmap() {
            Bitmap bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint();
            p.setAntiAlias(true);

            // Glow
            for (int i = 60; i > 30; i -= 5) {
                p.setColor(Color.argb(30, 255, 255, 100));
                c.drawCircle(60, 60, i, p);
            }
            // Sun
            p.setColor(Color.rgb(255, 255, 100));
            c.drawCircle(60, 60, 30, p);
            // Rays
            p.setStrokeWidth(3);
            p.setColor(Color.rgb(255, 240, 80));
            for (int i = 0; i < 12; i++) {
                double angle = i * Math.PI / 6;
                int x1 = (int) (60 + 35 * Math.cos(angle));
                int y1 = (int) (60 + 35 * Math.sin(angle));
                int x2 = (int) (60 + 55 * Math.cos(angle));
                int y2 = (int) (60 + 55 * Math.sin(angle));
                c.drawLine(x1, y1, x2, y2, p);
            }
            return bmp;
        }

        private Bitmap createCloudBitmap() {
            Bitmap bmp = Bitmap.createBitmap(150, 80, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint();
            p.setAntiAlias(true);
            p.setColor(Color.argb(180, 255, 255, 255));
            c.drawCircle(30, 40, 25, p);
            c.drawCircle(70, 30, 30, p);
            c.drawCircle(110, 40, 25, p);
            c.drawCircle(70, 50, 20, p);
            return bmp;
        }

        private Bitmap createButtonBitmap(String text, int w, int h) {
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint();
            p.setAntiAlias(true);

            // Button background
            p.setColor(Color.rgb(255, 215, 0));
            c.drawRoundRect(new RectF(0, 0, w, h), 20, 20, p);
            // Border
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4);
            p.setColor(Color.rgb(180, 140, 0));
            c.drawRoundRect(new RectF(2, 2, w - 2, h - 2), 20, 20, p);
            p.setStyle(Paint.Style.FILL);

            // Text
            p.setColor(Color.rgb(80, 50, 0));
            p.setTextSize(36);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            android.text.TextPaint tp = new android.text.TextPaint(p);
            android.text.StaticLayout sl = new android.text.StaticLayout(text, tp, w, android.text.Layout.Alignment.ALIGN_CENTER, 1, 0, false);
            c.save();
            c.translate(0, (h - sl.getHeight()) / 2);
            sl.draw(c);
            c.restore();
            return bmp;
        }

        private void initAudio() {
            // Audio placeholder - would use SoundPool or MediaPlayer with raw resources
        }

        private void playSound(int type) {
            // Placeholder for sound
        }

        public void resume() {
            playing = true;
            gameThread = new Thread(this);
            gameThread.start();
        }

        public void pause() {
            playing = false;
            try {
                if (gameThread != null) gameThread.join();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }

        @Override
        public void run() {
            while (playing) {
                long now = System.currentTimeMillis();
                long delta = now - lastFrameTime;
                if (delta >= 16) { // ~60 FPS
                    update(delta);
                    draw();
                    lastFrameTime = now;
                } else {
                    try {
                        Thread.sleep(16 - delta);
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                }
            }
        }

        private void update(long delta) {
            if (gameOver) return;

            // Update player
            player.update(delta);

            // Update animation
            animTimer += delta;
            if (animTimer > 100) {
                playerAnimFrame = (playerAnimFrame + 1) % 3;
                animTimer = 0;
            }

            // Spawn obstacles
            spawnTimer += delta;
            if (spawnTimer > 1500 + Math.random() * 1000) {
                spawnObstacle();
                spawnTimer = 0;
            }

            // Spawn coins
            coinSpawnTimer += delta;
            if (coinSpawnTimer > 2000 + Math.random() * 1500) {
                spawnCoin();
                coinSpawnTimer = 0;
            }

            // Update obstacles
            for (int i = obstacles.size() - 1; i >= 0; i--) {
                Obstacle obs = obstacles.get(i);
                obs.update(gameSpeed);
                if (obs.x + obs.width < 0) {
                    obstacles.remove(i);
                    score += 10;
                    if (score > highScore) {
                        highScore = score;
                        saveHighScore();
                    }
                } else if (checkCollision(player, obs)) {
                    gameOver = true;
                    playSound(2); // hit
                    createExplosion((int)(player.x + player.width / 2), (int)(player.y + player.height / 2));
                }
            }

            // Update coins
            for (int i = coins.size() - 1; i >= 0; i--) {
                Coin coin = coins.get(i);
                coin.update(gameSpeed);
                coin.rotation += 5;
                if (coin.x + coin.size < 0) {
                    coins.remove(i);
                } else if (checkCollision(player, coin)) {
                    coins.remove(i);
                    score += 50;
                    if (score > highScore) {
                        highScore = score;
                        saveHighScore();
                    }
                    playSound(1); // coin
                    createSparkle((int)(coin.x + coin.size / 2), (int)(coin.y + coin.size / 2));
                }
            }

            // Update background elements
            for (BackgroundElement be : bgElements) {
                be.update(gameSpeed * 0.3f);
                if (be.x + be.width < 0) {
                    be.x = screenWidth + 100;
                    be.y = (int) (Math.random() * screenHeight * 0.4);
                }
            }

            // Update particles
            for (int i = particles.size() - 1; i >= 0; i--) {
                Particle pt = particles.get(i);
                pt.update();
                if (pt.life <= 0) particles.remove(i);
            }

            // Increase difficulty
            gameSpeed = 12 + score / 500;
            if (gameSpeed > 30) gameSpeed = 30;
        }

        private void spawnObstacle() {
            int groundY = screenHeight - GROUND_Y_OFFSET;
            int type = new Random().nextInt(2) + 1;
            obstacles.add(new Obstacle(screenWidth + 50, groundY - OBSTACLE_HEIGHT, type));
        }

        private void spawnCoin() {
            int groundY = screenHeight - GROUND_Y_OFFSET;
            int y = groundY - PLAYER_HEIGHT - 50 - new Random().nextInt(100);
            coins.add(new Coin(screenWidth + 50, y));
        }

        private void createExplosion(int x, int y) {
            Random rand = new Random();
            for (int i = 0; i < 20; i++) {
                particles.add(new Particle(x, y,
                        (rand.nextFloat() - 0.5f) * 20,
                        (rand.nextFloat() - 0.5f) * 20 - 5,
                        Color.rgb(255, rand.nextInt(100) + 100, 0),
                        30 + rand.nextInt(30)));
            }
        }

        private void createSparkle(int x, int y) {
            Random rand = new Random();
            for (int i = 0; i < 10; i++) {
                particles.add(new Particle(x, y,
                        (rand.nextFloat() - 0.5f) * 15,
                        (rand.nextFloat() - 0.5f) * 15 - 3,
                        Color.rgb(255, 215 + rand.nextInt(40), 0),
                        20 + rand.nextInt(20)));
            }
        }

        private boolean checkCollision(Player p, Obstacle o) {
            return p.x < o.x + o.width - 20 &&
                    p.x + p.width - 20 > o.x &&
                    p.y < o.y + o.height - 20 &&
                    p.y + p.height - 20 > o.y;
        }

        private boolean checkCollision(Player p, Coin c) {
            return p.x < c.x + c.size - 10 &&
                    p.x + p.width - 10 > c.x &&
                    p.y < c.y + c.size - 10 &&
                    p.y + p.height - 10 > c.y;
        }

        private void draw() {
            if (holder.getSurface().isValid()) {
                canvas = holder.lockCanvas();
                drawFrame(canvas);
                holder.unlockCanvasAndPost(canvas);
            }
        }

        private void drawFrame(Canvas canvas) {
            // Sky gradient
            drawSkyGradient(canvas);

            // Sun
            canvas.drawBitmap(bgSun, screenWidth - 150, 30, paint);

            // Clouds
            for (BackgroundElement be : bgElements) {
                if (be.type == 2) {
                    canvas.drawBitmap(bgCloud, be.x, be.y, paint);
                }
            }

            // Pyramids (far background)
            for (BackgroundElement be : bgElements) {
                if (be.type == 1 || be.type == 0) {
                    canvas.drawBitmap(bgPyramid, be.x, screenHeight - GROUND_Y_OFFSET - 200, paint);
                }
            }

            // Ground sand
            int groundY = screenHeight - GROUND_Y_OFFSET;
            canvas.drawBitmap(bgSand, 0, groundY, paint);

            // Sand line
            paint.setColor(Color.rgb(180, 150, 90));
            canvas.drawRect(0, groundY, screenWidth, groundY + 5, paint);

            // Obstacles
            for (Obstacle obs : obstacles) {
                Bitmap img = (obs.type == 1) ? obstacleImg1 : obstacleImg2;
                canvas.drawBitmap(img, obs.x, obs.y, paint);
            }

            // Coins
            for (Coin coin : coins) {
                canvas.save();
                canvas.rotate(coin.rotation, coin.x + coin.size / 2, coin.y + coin.size / 2);
                // Scale based on rotation for 3D effect
                float scale = (float) (0.5 + 0.5 * Math.abs(Math.cos(Math.toRadians(coin.rotation))));
                canvas.scale(scale, 1, coin.x + coin.size / 2, coin.y + coin.size / 2);
                canvas.drawBitmap(coinImg, coin.x, coin.y, paint);
                canvas.restore();
            }

            // Player
            Bitmap playerImg;
            if (player.isJumping) {
                playerImg = playerImg1;
            } else {
                switch (playerAnimFrame) {
                    case 0: playerImg = playerImg1; break;
                    case 1: playerImg = playerImg2; break;
                    default: playerImg = playerImg3; break;
                }
            }
            canvas.drawBitmap(playerImg, player.x, player.y, paint);

            // Jump dust
            if (player.justLanded) {
                paint.setColor(Color.argb(150, 238, 203, 145));
                for (int i = 0; i < 5; i++) {
                    canvas.drawCircle(player.x + 20 + i * 10, groundY + 5, 5 + i * 2, paint);
                }
                player.justLanded = false;
            }

            // Particles
            for (Particle pt : particles) {
                paint.setColor(pt.color);
                paint.setAlpha(pt.life * 8);
                canvas.drawCircle(pt.x, pt.y, pt.size, paint);
            }

            // UI
            drawUI(canvas);

            // Game Over overlay
            if (gameOver) {
                drawGameOver(canvas);
            }
        }

        private void drawSkyGradient(Canvas canvas) {
            // Simple gradient sky
            android.graphics.LinearGradient gradient = new android.graphics.LinearGradient(
                    0, 0, 0, screenHeight - GROUND_Y_OFFSET,
                    new int[]{
                            Color.rgb(25, 50, 100),
                            Color.rgb(100, 150, 220),
                            Color.rgb(255, 200, 100)
                    },
                    new float[]{0, 0.6f, 1},
                    android.graphics.Shader.TileMode.CLAMP
            );
            paint.setShader(gradient);
            canvas.drawRect(0, 0, screenWidth, screenHeight - GROUND_Y_OFFSET, paint);
            paint.setShader(null);
        }

        private void drawUI(Canvas canvas) {
            // Score
            paint.setColor(Color.rgb(80, 50, 0));
            paint.setTextSize(48);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setFakeBoldText(true);
            canvas.drawText("النقاط: " + score, 30, 70, paint);

            // High score
            paint.setTextSize(32);
            paint.setColor(Color.rgb(120, 90, 30));
            canvas.drawText("أعلى: " + highScore, 30, 110, paint);

            // Speed indicator
            paint.setTextSize(24);
            paint.setColor(Color.rgb(150, 100, 20));
            canvas.drawText("السرعة: " + gameSpeed, screenWidth - 200, 50, paint);
        }

        private void drawGameOver(Canvas canvas) {
            // Dark overlay
            paint.setColor(Color.argb(180, 0, 0, 0));
            canvas.drawRect(0, 0, screenWidth, screenHeight, paint);

            // Game Over text
            paint.setColor(Color.rgb(255, 215, 0));
            paint.setTextSize(72);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            String gameOverText = "انتهت اللعبة";
            float textWidth = paint.measureText(gameOverText);
            canvas.drawText(gameOverText, (screenWidth - textWidth) / 2, screenHeight / 2 - 100, paint);

            // Final score
            paint.setColor(Color.WHITE);
            paint.setTextSize(48);
            String scoreText = "النقاط: " + score;
            textWidth = paint.measureText(scoreText);
            canvas.drawText(scoreText, (screenWidth - textWidth) / 2, screenHeight / 2 - 20, paint);

            // High score
            if (score >= highScore && score > 0) {
                paint.setColor(Color.rgb(255, 215, 0));
                paint.setTextSize(36);
                String hsText = "رقم قياسي جديد!";
                textWidth = paint.measureText(hsText);
                canvas.drawText(hsText, (screenWidth - textWidth) / 2, screenHeight / 2 + 30, paint);
            }

            // Restart button
            int btnW = btnRestart.getWidth();
            int btnH = btnRestart.getHeight();
            int btnX = (screenWidth - btnW) / 2;
            int btnY = screenHeight / 2 + 80;
            canvas.drawBitmap(btnRestart, btnX, btnY, paint);

            // Store button bounds for touch
            restartBtnRect = new Rect(btnX, btnY, btnX + btnW, btnY + btnH);
        }

        private Rect restartBtnRect;

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                float x = event.getX();
                float y = event.getY();

                if (gameOver && restartBtnRect != null && restartBtnRect.contains((int) x, (int) y)) {
                    restartGame();
                    return true;
                }

                if (!gameOver) {
                    player.jump();
                    playSound(0); // jump
                }
            }
            return true;
        }

        private void restartGame() {
            initGame();
        }

        // Inner classes
        class Player {
            float x, y;
            float velocityY;
            boolean isJumping;
            boolean justLanded;
            int width = PLAYER_WIDTH;
            int height = PLAYER_HEIGHT;
            final float GRAVITY = 0.8f;
            final float JUMP_FORCE = -24f;
            int groundY;

            Player(float x, float y) {
                this.x = x;
                this.y = y;
                this.groundY = (int) y;
            }

            void update(long delta) {
                if (isJumping) {
                    velocityY += GRAVITY;
                    y += velocityY;
                    if (y >= groundY) {
                        y = groundY;
                        isJumping = false;
                        velocityY = 0;
                        justLanded = true;
                    }
                }
            }

            void jump() {
                if (!isJumping) {
                    velocityY = JUMP_FORCE;
                    isJumping = true;
                }
            }
        }

        class Obstacle {
            float x, y;
            int width = OBSTACLE_WIDTH;
            int height = OBSTACLE_HEIGHT;
            int type;

            Obstacle(float x, float y, int type) {
                this.x = x;
                this.y = y;
                this.type = type;
            }

            void update(int speed) {
                x -= speed;
            }
        }

        class Coin {
            float x, y;
            int size = COIN_SIZE;
            float rotation = 0;

            Coin(float x, float y) {
                this.x = x;
                this.y = y;
            }

            void update(int speed) {
                x -= speed;
            }
        }

        class BackgroundElement {
            float x, y;
            int width, height;
            int type; // 0=pyramid, 1=pyramid far, 2=cloud

            BackgroundElement(float x, float y, int type) {
                this.x = x;
                this.y = y;
                this.type = type;
                if (type == 0 || type == 1) {
                    width = 300;
                    height = 200;
                } else {
                    width = 150;
                    height = 80;
                }
            }

            void update(float speed) {
                x -= speed;
            }
        }

        class Particle {
            float x, y;
            float vx, vy;
            int color;
            int life;
            int maxLife;
            int size = 4;

            Particle(float x, float y, float vx, float vy, int color, int life) {
                this.x = x;
                this.y = y;
                this.vx = vx;
                this.vy = vy;
                this.color = color;
                this.life = life;
                this.maxLife = life;
            }

            void update() {
                x += vx;
                y += vy;
                vy += 0.3; // gravity
                life--;
                size = Math.max(1, (int) (4 * life / (float) maxLife));
            }
        }
    }
}