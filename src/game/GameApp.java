package game;

import static com.raylib.Raylib.*;
import static com.raylib.Colors.*;
import com.raylib.Raylib.*;
import java.nio.file.*;
import java.util.*;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.GraphicsEnvironment;

class GameApp {
    private static final int W = 600, H = 900;

    // Converts real window mouse coordinates into the original 600x900 game coordinates.
    private Vector2 getVirtualMousePosition() {
        float scale = Math.min((float) GetScreenWidth() / W, (float) GetScreenHeight() / H);
        float offsetX = (GetScreenWidth() - W * scale) * 0.5f;
        float offsetY = (GetScreenHeight() - H * scale) * 0.5f;
        Vector2 mouse = GetMousePosition();
        return new Vector2().x((mouse.x() - offsetX) / scale).y((mouse.y() - offsetY) / scale);
    }

    private enum Screen {
        MENU, LOGIN, REGISTER, FORGOT, PLAYING, PAUSED, GAME_OVER, LEADERBOARD, SETTINGS, ABOUT, SHOP, PROFILE,
        INVENTORY, MISSIONS, DAILY_REWARD, BOSS_GALLERY, ADMIN_LOGIN, ADMIN_PANEL
    }

    private Screen screen = Screen.REGISTER;
    private final DataStore db = new DataStore();
    private final AudioManager audio = new AudioManager();
    private DataStore.User user;
    private final Map<String, Texture> tex = new HashMap<>();
    private final Map<String, Texture> leaderboardAvatars = new HashMap<>();
    private Texture profileTexture;
    private String profileImagePath = "";
    private boolean exit = false, musicOn = true;
    private String usernameInput = "", passwordInput = "", confirmInput = "", recoveryInput = "",
            adminPasswordInput = "", adminSelected = "", notice = "",
            noticeKind = "info";
    private boolean usernameFocus = true, passwordFocus = false, passwordVisible = false,ResPasswordVisible = false,
            confirmPasswordVisible = false, confirmFocus = false, recoveryFocus = false, recoveryFocusVisible;
    private float draftMusic = 0.45f, draftSfx = 0.75f;
    private boolean draftShake = true;
    private int combo = 0, comboTimer = 0;
    private long lastKillAt = 0;
    private float fpsAverage = 60;
    private final long startedAt = System.currentTimeMillis();
    private static final String[] SHIP_NAMES = {
            "STARTING FIGHTER", "AEGIS STRIKER", "NOVA STRIKER",
            "PHANTOM WING", "TITAN GUARD", "SHADOW HUNTER", "GALAXY REAPER"
    };
    private static final int[] SHIP_COSTS = {
            0, 1000, 2000, 3500, 5500, 8000, 12000
    };
    private static final int[] SHIP_LEVELS = {
            1, 3, 5, 8, 12, 16, 20
    };
    private float menuTime = 0, bgScroll = 0, spawnTimer = 0, shootTimer = 0, bossTimer = 0, bannerTimer = 0, shake = 0;
    private int playerX = 300, playerY = 755, hp = 100, score = 0, coinsRun = 0, stage = 1, killsStage = 0,
            runKills = 0, runBosses = 0;
    private int bossHP = 0, bossMaxHP = 1, bossX = 300, bossDir = 1, bossPhase = 1;
    private float sectorFlash = 0, bossIntroTimer = 0, bossMoveTime = 0;
    private float bossBackgroundFade = 0f;
    private boolean sectorColorChanged = false;
    private boolean bossActive = false, bossPending = false, rapidFire = false, shield = false, doubleShot = false;
    private float rapidTimer = 0, shieldTimer = 0, doubleTimer = 0, wingmanTimer = 0;
    private int bulletPowerLevel = 0;
    private float bulletUpgradeTimer = 0f;
    private float wingmanShootTimer = 0;
    private String banner = "";
    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<Shot> shots = new ArrayList<>(), enemyShots = new ArrayList<>();
    private final ArrayList<Blast> blasts = new ArrayList<>();
    private final ArrayList<Drop> drops = new ArrayList<>();
    private final ArrayList<Star> stars = new ArrayList<>();
    private final ArrayList<Texture> animatedBgFrames = new ArrayList<>();
    private float animatedBgTimer = 0;
    private int animatedBgFrame = 0;
    private final Random random = new Random();
    private int difficulty = 2;

    // hardcore is intentionally selected by default
    GameApp() {
        for (int i = 0; i < 95; i++)
            stars.add(new Star(random.nextInt(W), random.nextInt(H), 0.8f + random.nextFloat() * 2.8f,
                    random.nextFloat() * 2 + 0.5f));
    }

    // background ni sija
    void load() {
        db.load();
        for (int i = 1; i <= 66; i++) {
            String framePath = String.format("assets/backgrounds/space_bg_frames/frame_%04d.png", i);
            try {
                if (!Files.exists(Paths.get(framePath)))
                    break;
                Texture frame = LoadTexture(framePath);
                if (frame != null)
                    animatedBgFrames.add(frame);
            } catch (Throwable t) {
                ErrorLogger.log("Background frame load: " + framePath, t);
                break;
            }
        }
        if (!animatedBgFrames.isEmpty())
            ErrorLogger.info("Animated background loaded: " + animatedBgFrames.size() + " frames");
        loadTexture("eyeShow", "assets/ui/eye_show.png");
        loadTexture("eyeHide", "assets/ui/eye_hide.png");
        loadTexture("player", "assets/players/player.png");
        for (int i = 0; i <= 10; i++) {
            loadTexture("enemy" + i, "assets/enemies/enemy_" + i + ".png");
        }
        for (int i = 0; i < 7; i++) {
            loadTexture("plane" + i, "assets/players/plane_" + i + ".png");
        }
        for (int i = 1; i <= 6; i++)
            loadTexture("power" + (i - 1), "assets/powerups/power_" + i + ".png");
        for (int i = 0; i < 3; i++)
            loadTexture("planet" + i, "assets/planets/planet_" + i + ".png");
        loadTexture("enemy", "assets/enemies/enemy.png");
        String[] bossFiles = {
                "crimson_destroyer", "frost_reaper", "void_emperor", "solar_titan", "galaxy_nemesis"
        };
        for (int i = 0; i < bossFiles.length; i++)
            loadTexture("boss" + i, "assets/bosses/" + bossFiles[i] + ".png");
        loadTexture("bullet", "assets/bullets/player_bullet.png");
        loadTexture("explosion", "assets/effects/explosion.png");
        audio.load(db.sfxVolume);
        audio.setMusicVolume(db.musicVolume);
        String[] required = {
                "assets/backgrounds/space_bg_frames/frame_%04d.png",
                "assets/players/player.png", "assets/bullets/player_bullet.png",
                "assets/effects/explosion.png", "assets/sounds/shoot.wav", "assets/sounds/explosion.wav"
        };
        for (String file : required) {
            if (!Files.exists(Paths.get(file)))
                ErrorLogger.info("ASSET CHECK FAILED: " + file);
        }
        for (int i = 0; i < 11; i++) {
            String file = "assets/enemies/enemy_" + i + ".png";
            if (!Files.exists(Paths.get(file)))
                ErrorLogger.info("ASSET CHECK FAILED: " + file);
        }
        for (int i = 0; i < 7; i++) {
            String file = "assets/players/plane_" + i + ".png";
            if (!Files.exists(Paths.get(file)))
                ErrorLogger.info("ASSET CHECK FAILED: " + file);
        }
        String[] bossAssets = { "crimson_destroyer", "frost_reaper", "void_emperor", "solar_titan", "galaxy_nemesis" };
        for (String name : bossAssets) {
            String file = "assets/bosses/" + name + ".png";
            if (!Files.exists(Paths.get(file)))
                ErrorLogger.info("ASSET CHECK FAILED: " + file);
        }
    }

    private void loadTexture(String key, String path) {
        try {
            if (Files.exists(Paths.get(path)))
                tex.put(key, LoadTexture(path));
        } catch (Throwable t) {
            ErrorLogger.log("Asset load: " + path, t);
        }
    }

    boolean shouldExit() {
        return exit;
    }

    void close() {
        db.saveUsers();
        db.saveScores();
        db.saveSettings();
        for (Texture avatar : leaderboardAvatars.values())
            try {
                UnloadTexture(avatar);
            } catch (Throwable ignored) {
            }
        audio.close();
        for (Texture frame : animatedBgFrames)
            try {
                UnloadTexture(frame);
            } catch (Throwable ignored) {
            }
        if (profileTexture != null)
            try {
                UnloadTexture(profileTexture);
            } catch (Throwable ignored) {
            }
        for (Texture t : tex.values())
            try {
                UnloadTexture(t);
            } catch (Throwable ignored) {
            }
    }

    void update(float dt) {
        audio.update();
        menuTime += dt;
        if (!animatedBgFrames.isEmpty()) {
            animatedBgTimer += dt;
            if (animatedBgTimer >= 0.10f) {
                animatedBgTimer -= 0.10f;
                animatedBgFrame = (animatedBgFrame + 1) % animatedBgFrames.size();
            }
        }
        bgScroll += dt * (screen == Screen.PLAYING ? 95 : 22);
        if (bgScroll > H)
            bgScroll -= H;
        for (Star s : stars) {
            s.y += s.speed * dt * (screen == Screen.PLAYING ? 1.7f : 0.6f);
            if (s.y > H) {
                s.y = -3;
                s.x = random.nextInt(W);
            }
        }
        if (screen == Screen.LOGIN || screen == Screen.REGISTER || screen == Screen.FORGOT)
            updateTextInput();
        if (screen == Screen.PLAYING)
            updateGame(dt);
        if (bannerTimer > 0)
            bannerTimer -= dt;
        if (sectorFlash > 0)
            sectorFlash = Math.max(0, sectorFlash - dt);
        if (bossBackgroundFade > 0)
            bossBackgroundFade = Math.max(0, bossBackgroundFade - dt * 0.25f);
        if (shake > 0)
            shake = Math.max(0, shake - dt * 22);
        if (IsKeyPressed(KEY_ESCAPE)) {
            if (screen == Screen.PLAYING)
                screen = Screen.PAUSED;
            else if (screen == Screen.PAUSED)
                screen = Screen.PLAYING;
            else if (screen != Screen.MENU)
                screen = (user == null ? Screen.LOGIN : Screen.MENU);
        }
        if (IsKeyPressed(KEY_F11))
            ToggleFullscreen();
    }

    private void updateTextInput() {
        if (IsMouseButtonPressed(MOUSE_BUTTON_LEFT)) {
            Vector2 m = getVirtualMousePosition();
            usernameFocus = m.y() >= 350 && m.y() < 410;
            passwordFocus = (screen == Screen.LOGIN && m.y() >= 445 && m.y() < 505)
                    || (screen == Screen.REGISTER && m.y() >= 430 && m.y() < 480)
                    || (screen == Screen.FORGOT && m.y() >= 520 && m.y() < 570);
            confirmFocus = (screen == Screen.REGISTER && m.y() >= 505 && m.y() < 555)
                    || (screen == Screen.FORGOT && m.y() >= 605 && m.y() < 655);
            recoveryFocus = (screen == Screen.REGISTER && m.y() >= 600 && m.y() < 655)
                    || (screen == Screen.FORGOT && m.y() >= 435 && m.y() < 485);
            if (usernameFocus || passwordFocus || confirmFocus || recoveryFocus) {
                notice = "";
                noticeKind = "info";
            }
        }
        if (IsKeyPressed(KEY_TAB)) {
            if (usernameFocus) {
                usernameFocus = false;
                passwordFocus = true;
                confirmFocus = false;
            } else if (passwordFocus && (screen == Screen.REGISTER || screen == Screen.FORGOT)) {
                usernameFocus = false;
                passwordFocus = false;
                confirmFocus = true;
            } else {
                usernameFocus = true;
                passwordFocus = false;
                confirmFocus = false;
            }
        }
        if (IsKeyPressed(KEY_BACKSPACE)) {
            if (usernameFocus && !usernameInput.isEmpty())
                usernameInput = usernameInput.substring(0, usernameInput.length() - 1);
            else if (recoveryFocus && !recoveryInput.isEmpty())
                recoveryInput = recoveryInput.substring(0, recoveryInput.length() - 1);
            else if (confirmFocus && !confirmInput.isEmpty())
                confirmInput = confirmInput.substring(0, confirmInput.length() - 1);
            else if (passwordFocus && !passwordInput.isEmpty())
                passwordInput = passwordInput.substring(0, passwordInput.length() - 1);
            else if (screen == Screen.FORGOT && !recoveryInput.isEmpty())
                recoveryInput = recoveryInput.substring(0, recoveryInput.length() - 1);
            notice = "";
            noticeKind = "info";
        }
        int c;
        while ((c = GetCharPressed()) > 0) {
            if (c >= 32 && c <= 126) {
                if (usernameFocus && usernameInput.length() < 16)
                    usernameInput += (char) c;
                else if (recoveryFocus && recoveryInput.length() < 12)
                    recoveryInput += (char) c;
                else if (confirmFocus && confirmInput.length() < 32)
                    confirmInput += (char) c;
                else if (passwordFocus && passwordInput.length() < 32)
                    passwordInput += (char) c;
                else if (screen == Screen.FORGOT && !confirmFocus && recoveryInput.length() < 12)
                    recoveryInput += (char) c;
                notice = "";
                noticeKind = "info";
            }
        }
        if (IsKeyPressed(KEY_ENTER))
            submitAccount();
    }

    
    
    private void submitAccount() {
        if (screen == Screen.FORGOT) {
            if (db.resetPassword(usernameInput, recoveryInput, passwordInput, confirmInput)) {
                notice = "PASSWORD UPDATED. PLEASE LOGIN.";
                noticeKind = "good";
                screen = Screen.LOGIN;
                passwordInput = "";
                confirmInput = "";
                recoveryInput = "";
            } else {
                notice = "RESET FAILED. CHECK USERNAME, PIN, AND PASSWORDS.";
                noticeKind = "bad";
            }
        } else if (screen == Screen.REGISTER) {
            String error = db.registrationError(usernameInput, passwordInput, confirmInput);
            if (error.isEmpty() && db.register(usernameInput, passwordInput, recoveryInput)) {
                user = null;
                notice = "ACCOUNT CREATED. PLEASE LOGIN.";
                noticeKind = "good";
                screen = Screen.LOGIN;
                passwordInput = "";
                confirmInput = "";
                recoveryInput = "";
                usernameFocus = true;
                audio.play("power");
            } else {
                notice = error.isEmpty() ? "ACCOUNT CREATION FAILED. PLEASE TRY AGAIN." : error;
                noticeKind = "bad";
            }
        } else {
            DataStore.User found = db.login(usernameInput, passwordInput);
            if (found != null) {
                user = found;
                notice = "WELCOME BACK, " + user.name.toUpperCase() + "!";
                noticeKind = "good";
                screen = Screen.MENU;
                audio.play("power");
            } else {
                notice = "LOGIN FAILED. CHECK YOUR DETAILS.";
                noticeKind = "bad";
            }
        }
    }

    private void updateGame(float dt) {
        if (IsKeyPressed(KEY_P)) {
            screen = Screen.PAUSED;
            return;
        }
        int shipNow = parseShip(user == null ? "0" : user.equippedShip);
        float move = (310 + (shipNow == 1 ? 62 : shipNow == 2 ? 82 : shipNow == 5 ? 31 : shipNow == 6 ? 48 : 0)) * dt;
        if (IsKeyDown(KEY_A) || IsKeyDown(KEY_LEFT))
            playerX -= (int) move;
        if (IsKeyDown(KEY_D) || IsKeyDown(KEY_RIGHT))
            playerX += (int) move;
        if (IsKeyDown(KEY_W) || IsKeyDown(KEY_UP))
            playerY -= (int) move;
        if (IsKeyDown(KEY_S) || IsKeyDown(KEY_DOWN))
            playerY += (int) move;
        playerX = Math.max(34, Math.min(W - 34, playerX));
        playerY = Math.max(105, Math.min(H - 48, playerY));
        shootTimer += dt;
        float shipRate = parseShip(user == null ? "0" : user.equippedShip) == 3 ? 0.045f
                : (parseShip(user == null ? "0" : user.equippedShip) == 5 ? 0.025f
                        : (parseShip(user == null ? "0" : user.equippedShip) == 2 ? 0.035f : 0));
        float fireRate = 0.24f - (user != null ? user.fireLevel * 0.025f : 0) - shipRate;
        if (rapidFire)
            fireRate = 0.085f;
        if (shootTimer >= Math.max(0.075f, fireRate)) {
            int pattern = bulletPowerLevel;
            if (pattern == 0) {
                shots.add(new Shot(playerX, playerY - 42, -610, true, damage()));
            } else if (pattern == 1) {
                shots.add(new Shot(playerX, playerY - 42, -610, true, damage()));
                shots.add(new Shot(playerX - 17, playerY - 24, -610, true, damage()));
                shots.add(new Shot(playerX + 17, playerY - 24, -610, true, damage()));
            } else {
                shots.add(new Shot(playerX, playerY - 42, -610, true, damage()));
                shots.add(new Shot(playerX - 17, playerY - 24, -610, true, damage()));
                shots.add(new Shot(playerX + 17, playerY - 24, -610, true, damage()));
                shots.add(new Shot(playerX - 32, playerY - 10, -610, true, damage()));
                shots.add(new Shot(playerX + 32, playerY - 10, -610, true, damage()));
            }
            shootTimer = 0;
            audio.play("shoot");
        }
        rapidTimer = Math.max(0, rapidTimer - dt);
        shieldTimer = Math.max(0, shieldTimer - dt);
        doubleTimer = Math.max(0, doubleTimer - dt);
        wingmanTimer = Math.max(0, wingmanTimer - dt);
        bulletUpgradeTimer = Math.max(0, bulletUpgradeTimer - dt);
        if (bulletUpgradeTimer <= 0) {
            bulletPowerLevel = 0;
        }
        rapidFire = rapidTimer > 0;
        shield = shieldTimer > 0;
        doubleShot = doubleTimer > 0;
        if (wingmanTimer > 0) {
            wingmanShootTimer += dt;
            if (wingmanShootTimer >= 0.48f) {
                wingmanShootTimer = 0;
                shots.add(new Shot(playerX - 48, playerY - 18, -300, true, Math.max(10, damage() / 2)));
                shots.add(new Shot(playerX + 48, playerY - 18, -300, true, Math.max(10, damage() / 2)));
            }
        } else {
            wingmanShootTimer = 0;
        }
        spawnTimer += dt;
        float spawnRate = Math.max(0.30f, 0.60f - stage * 0.055f);
        int enemyCap = 15 + Math.min(8, stage);
        int waveGoal = 30 + Math.min(stage, 8) * 2;
        if (!bossPending && (bossActive || killsStage < waveGoal)
                && spawnTimer >= spawnRate && enemies.size() < enemyCap) {
            enemies.add(new Enemy(random.nextInt(48, W - 48), -65, enemyType()));
            spawnTimer = 0;
        }
        if (!bossActive && !bossPending && killsStage >= waveGoal && enemies.isEmpty()) {
            startBoss();
        }
        if (bossPending) {
            bossIntroTimer -= dt;
            if (bossIntroTimer <= 0) {
                bossPending = false;
                bossActive = true;
                bossTimer = 0;
                banner = "BOSS HAS ENTERED THE SECTOR";
                bannerTimer = 2.0f;
                audio.play("boss");
            }
        }
        for (int i = enemies.size() - 1; i >= 0; i--) {
            Enemy e = enemies.get(i);
            e.update(dt, stage);
            if (e.type == 3 && e.fireTimer >= 1.35f) {
                enemyShots.add(new Shot(e.x, e.y + 20, (playerX - e.x) * 0.30f, 235 + stage * 7, false, 0));
                e.fireTimer = 0;
            }
            if (e.y > H + 80) {
                enemies.remove(i);
                continue;
            }
            if (dist(playerX, playerY, e.x, e.y) < e.radius() + 24) {
                enemies.remove(i);
                damagePlayer(e.type == 3 ? 18 : 13);
                addBlast(e.x, e.y, 0.42f);
            }
        }
        for (int i = shots.size() - 1; i >= 0; i--) {
            Shot s = shots.get(i);
            s.y += s.vy * dt;
            if (s.y < -30) {
                shots.remove(i);
                continue;
            }
            boolean hit = false;
            for (int j = enemies.size() - 1; j >= 0; j--) {
                Enemy e = enemies.get(j);
                if (dist(s.x, s.y, e.x, e.y) < e.radius() + 8) {
                    e.hp -= s.damage;
                    shots.remove(i);
                    hit = true;
                    if (e.hp <= 0) {
                        killEnemy(e);
                    }
                    break;
                }
            }
            if (!hit && bossActive && dist(s.x, s.y, bossX, 170) < Math.max(72, bossHalfWidth() * 0.72f)) {
                bossHP -= s.damage;
                shots.remove(i);
                hit = true;
                if (bossHP <= 0)
                    defeatBoss();
            }
        }
        if (bossActive) {
            bossTimer += dt;
            // Keep the entire boss sprite inside the playfield, not just its center.
            float halfWidth = bossHalfWidth();
            float leftLimit = halfWidth + 12;
            float rightLimit = W - halfWidth - 12;
            if (rightLimit < leftLimit) {
                leftLimit = W * 0.35f;
                rightLimit = W * 0.65f;
            }
            bossMoveTime += dt;
            float center = (leftLimit + rightLimit) * 0.5f;
            float span = Math.max(35f, (rightLimit - leftLimit) * 0.46f);
            float wave = (float) Math.sin(bossMoveTime * (0.72f + Math.min(stage, 10) * 0.035f));
            bossX = Math.max((int) leftLimit, Math.min((int) rightLimit, (int) (center + wave * span)));
            float ratio = (float) bossHP / bossMaxHP;
            bossPhase = ratio < 0.25f ? 3 : ratio < 0.60f ? 2 : 1;
            float rate = bossPhase == 3 ? 0.42f : bossPhase == 2 ? 0.65f : 0.9f;
            if (bossTimer >= rate) {
                bossTimer = 0;
                fireBossPattern();
            }
        }
        for (int i = enemyShots.size() - 1; i >= 0; i--) {
            Shot s = enemyShots.get(i);
            s.y += s.vy * dt;
            s.x += s.vx * dt;
            if (s.y > H + 30 || s.x < -30 || s.x > W + 30) {
                enemyShots.remove(i);
                continue;
            }
            if (dist(s.x, s.y, playerX, playerY) < 28) {
                enemyShots.remove(i);
                damagePlayer(9);
            }
        }
        for (int i = drops.size() - 1; i >= 0; i--) {
            Drop d = drops.get(i);
            d.y += 105 * dt;
            if (dist(d.x, d.y, playerX, playerY) < 32) {
                recordPickup(d.type);
                applyDrop(d.type);
                drops.remove(i);
                audio.play("power");
            } else if (d.y > H + 30)
                drops.remove(i);
        }
        for (int i = blasts.size() - 1; i >= 0; i--) {
            blasts.get(i).time += dt;
            if (blasts.get(i).time > blasts.get(i).life)
                blasts.remove(i);
        }
        if (hp <= 0)
            finishRun();
    }

    private float bossHalfWidth() {
        Texture boss = tex.get("boss" + ((stage - 1) % 5));
        if (boss == null)
            return 112;
        float displayWidth = Math.min(250f, boss.width() * 0.72f);
        return displayWidth * 0.5f;
    }

    private int damage() {
        int ship = parseShip(user == null ? "0" : user.equippedShip);
        return 25 + (user != null ? user.damageLevel * 7 : 0)
                + (ship == 4 ? 8 : ship == 5 ? 4 : ship == 6 ? 6 : ship == 2 ? 5 : 0);
    }

    private int maxHp() {
        int ship = parseShip(user == null ? "0" : user.equippedShip);
        return 100 + (user != null ? user.shieldLevel * 5 : 0) + (ship == 4 ? 25 : ship == 5 ? 10 : 0);
    }

    private int enemyType() {
    int r = random.nextInt(100);

    if (stage >= 2 && r < 10)
        return 1;
    if (stage >= 2 && r < 20)
        return 2;

    if (stage >= 3 && r < 30)
        return 3;
    if (stage >= 3 && r < 40)
        return 4;

    if (stage >= 4 && r < 50)
        return 5;
    if (stage >= 4 && r < 60)
        return 6;

    if (stage >= 5 && r < 70)
        return 7;
    if (stage >= 5 && r < 80)
        return 8;

    if (stage >= 6 && r < 90)
        return 9;
    if (stage >= 6 && r < 100)
        return 10;

    return 0;
}

    private void killEnemy(Enemy e) {
        enemies.remove(e);
        addBlast(e.x, e.y, 0.38f);
        audio.play("explosion");
        killsStage++;
        runKills++;
        long now = System.currentTimeMillis();
        combo = now - lastKillAt < 2400 ? combo + 1 : 1;
        lastKillAt = now;
        int points = 5 + random.nextInt(9) + e.type * 2 + Math.min(8, combo);
        score += points;
        coinsRun += 2;
        if (random.nextFloat() < 0.13f)
            drops.add(new Drop(e.x, e.y, random.nextInt(6)));
    }

    private void startBoss() {
        bossPending = true;
        bossActive = false;
        bossIntroTimer = 4.2f;
        bossHP = (int) Math.min(120000, 1450 * Math.pow(1.16, stage - 1));
        bossMaxHP = bossHP;
        bossX = W / 2;
        bossDir = 1;
        bossTimer = 0;
        bossMoveTime = 0;
        bossPhase = 1;
        banner = "WARNING  //  BOSS APPROACHING";
        bannerTimer = 4.2f;
    }

    private void fireBossPattern() {
        int bossIndex = (stage - 1) % 5;
        // Distinct, readable arcade patterns: fan, focused pair, and alternating about
        // ni siya sa boss patterns
        // spread.
        if (bossIndex == 0 || bossPhase == 1) {
            int n = bossPhase == 3 ? 9 : bossPhase == 2 ? 7 : 5;
            for (int i = 0; i < n; i++) {
                float offset = (i - (n - 1) / 2f) * 0.16f;
                enemyShots.add(new Shot(bossX, 205, offset * 270, 245 + stage * 5, false, 0));
            }
        } else if (bossIndex == 1) {
            for (int side = -1; side <= 1; side += 2) {
                enemyShots.add(new Shot(bossX + side * 28, 205, side * (bossPhase == 3 ? 110 : 75), 280 + stage * 5,
                        false, 0));
            }
            if (bossPhase >= 2)
                enemyShots.add(new Shot(bossX, 205, 0, 300 + stage * 5, false, 0));
        } else if (bossIndex == 2) {
            int n = bossPhase == 3 ? 8 : 6;
            for (int i = 0; i < n; i++) {
                float offset = (i - (n - 1) / 2f) * 0.12f;
                enemyShots.add(new Shot(bossX, 205, offset * 330, 260 + stage * 6, false, 0));
            }
        } else if (bossIndex == 3) {
            float target = (playerX - bossX) * 0.22f;
            enemyShots.add(new Shot(bossX - 22, 205, target - 75, 290 + stage * 5, false, 0));
            enemyShots.add(new Shot(bossX + 22, 205, target + 75, 290 + stage * 5, false, 0));
            if (bossPhase == 3)
                enemyShots.add(new Shot(bossX, 205, target, 320 + stage * 5, false, 0));
        } else {
            int n = bossPhase == 3 ? 9 : 5;
            for (int i = 0; i < n; i++) {
                float angle = (i - (n - 1) / 2f) * 0.22f;
                enemyShots.add(new Shot(bossX, 205, (float) Math.sin(angle) * 310, 280 + stage * 5, false, 0));
            }
        }
    }

    private void defeatBoss() {
        bossActive = false;
        bossPending = false;
        runBosses++;
        score += 150 + stage * 30;
        coinsRun += 35 + stage * 5;
        addBlast(bossX, 150, 1.25f);
        enemies.clear();
        enemyShots.clear();
        stage++;
        killsStage = 0;
        sectorFlash = 1.25f;
        bossBackgroundFade = 1.0f;
        sectorColorChanged = true;
        banner = "SECTOR CLEARED  //  STAGE " + stage;
        bannerTimer = 3.4f;
        audio.play("explosion");
        if (user != null) {
            user.bosses++;
            user.highestStage = Math.max(user.highestStage, stage);
            db.saveUsers();
        }
    }

    private void damagePlayer(int amount) {
        if (shield)
            return;
        hp -= amount;
        audio.play("hit");
        if (db.screenShake)
            shake = 7;
        if (hp < 0)
            hp = 0;
    }

    private void applyDrop(int type) {
        switch (type) {
            case 0:
                hp = Math.min(maxHp(), hp + 20);
                banner = "HULL REPAIRED";
                break;
            case 1:
                bulletPowerLevel = 1;
                bulletUpgradeTimer = 10f;
                banner = "BULLET UPGRADE +2";
                break;

            case 2:
                bulletPowerLevel = 2;
                bulletUpgradeTimer = 10f;
                banner = "BULLET UPGRADE +4";
                break;
            case 3:
                shieldTimer = 8;
                banner = "ENERGY SHIELD";
                break;
            case 4:
                wingmanTimer = 12;
                banner = "WINGMAN DEPLOYED";
                break;
            default:
                rapidTimer = 8;
                banner = "RAPID FIRE";
                break;
        }
        bannerTimer = 1.5f;
    }

    private void addBlast(float x, float y, float life) {
        blasts.add(new Blast(x, y, life));
    }

    private void finishRun() {
        screen = Screen.GAME_OVER;
        if (user != null) {
            user.games++;
            user.kills += runKills;
            user.coins += coinsRun;
            user.best = Math.max(user.best, score);
            user.highestStage = Math.max(user.highestStage, stage);
            db.saveUsers();
            db.saveScores();
        }
    }

    private void newRun() {
        if (user == null) {
            notice = "Please login first.";
            return;
        }
        playerX = 300;
        playerY = 755;
        hp = maxHp();
        score = 0;
        coinsRun = 0;
        stage = 1;
        killsStage = 0;
        runKills = 0;
        runBosses = 0;
        bossActive = false;
        bossPending = false;
        bossHP = 0;
        spawnTimer = 0;
        shootTimer = 0;
        bossTimer = 0;
        bossIntroTimer = 0;
        enemies.clear();
        shots.clear();
        enemyShots.clear();
        blasts.clear();
        drops.clear();
        rapidTimer = shieldTimer = doubleTimer = wingmanTimer = wingmanShootTimer = 0;
        bulletPowerLevel = 0;
        screen = Screen.PLAYING;
    }

    void draw() {
        ClearBackground(new Color().r((byte) 4).g((byte) 7).b((byte) 22).a((byte) 255));
        drawBackground();
        switch (screen) {
            case MENU:
                drawMenu();
                break;
            case LOGIN:
            case REGISTER:
            case FORGOT:
                drawAccount();
                break;
            case PLAYING:
                drawGame();
                break;
            case PAUSED:
                drawGame();
                drawPause();
                break;
            case GAME_OVER:
                drawGame();
                drawGameOver();
                break;
            case LEADERBOARD:
                drawLeaderboard();
                break;
            case SETTINGS:
                drawSettings();
                break;
            case ABOUT:
                drawAbout();
                break;
            case SHOP:
                drawShop();
                break;
            case PROFILE:
                drawProfile();
                break;
            case INVENTORY:
                drawInventory();
                break;
            case MISSIONS:
                drawMissions();
                break;
            case DAILY_REWARD:
                drawDailyReward();
                break;
            case BOSS_GALLERY:
                drawBossGallery();
                break;
        }
        if (!notice.isEmpty() && screen != Screen.LOGIN && screen != Screen.REGISTER) {
            Color c = noticeKind.equals("bad") ? new Color().r((byte) 255).g((byte) 90).b((byte) 105).a((byte) 255)
                    : SKYBLUE;
            DrawText(notice, 22, 865, 13, c);
        }
        DrawText("F11  FULLSCREEN", W - 142, H - 24, 11,
                new Color().r((byte) 125).g((byte) 150).b((byte) 180).a((byte) 190));
    }

    private void drawBackground() {
        Texture bg;
        if (!animatedBgFrames.isEmpty()) {
            bg = animatedBgFrames.get(animatedBgFrame);
        } else {
            bg = tex.get("bg" + ((stage - 1) % 6));
            if (bg == null)
                bg = tex.get("bg0");
        }
        Color tint = sectorColorChanged ? stageTint() : WHITE;
        if (bg != null) {
            float scale = Math.max((float) W / bg.width(), (float) H / bg.height());
            float sw = W / scale, sh = H / scale;
            float sx = (bg.width() - sw) / 2, sy = (bg.height() - sh) / 2;
            DrawTexturePro(bg, new Rectangle().x(sx).y(sy).width(sw).height(sh),
                    new Rectangle().x(0).y(0).width(W).height(H), new Vector2().x(0).y(0), 0, tint);
        } else {
            DrawRectangleGradientV(0, 0, W, H, new Color().r((byte) 8).g((byte) 14).b((byte) 42).a((byte) 255),
                    new Color().r((byte) 20).g((byte) 5).b((byte) 35).a((byte) 255));
        }
        //planet ni nga part pre kani is gina make sure nga dili siya maka samok sa game play.
        if (screen == Screen.PLAYING || screen == Screen.PAUSED || screen == Screen.GAME_OVER) {
            drawPlanets();
        }

        if (bossBackgroundFade > 0) {
            int alpha = (int) (bossBackgroundFade * 100);

            DrawRectangle(0, 0, W, H,
                    new Color().r((byte) 255).g((byte) 65).b((byte) 25).a((byte) alpha));
        }

        // Keep subtle star particles above the animated.
        for (Star s : stars) {
            DrawCircle((int) s.x, (int) s.y, s.size,
                    new Color().r((byte) 255).g((byte) 255).b((byte) 150).a((byte) 180));
        }
        if (sectorFlash > 0) {
            int alpha = (int) (Math.min(1f, sectorFlash / 1.25f) * 95);

            DrawRectangle(0, 0, W, H,
                    new Color().r((byte) 80).g((byte) 185).b((byte) 255).a((byte) alpha));
        }
        DrawRectangleGradientV(0, 0, W, 130, new Color().r((byte) 3).g((byte) 7).b((byte) 22).a((byte) 160),
                new Color().r((byte) 3).g((byte) 7).b((byte) 22).a((byte) 0));
    }

    private void drawPlanets() {
        int mainIndex = (stage - 1) % 3;
        Texture mainPlanet = tex.get("planet" + mainIndex);
        Texture distantPlanet = tex.get("planet" + ((mainIndex + 1) % 3));

        // Main planet
        if (mainPlanet != null) {
            float driftX = (float) Math.sin(menuTime * 0.18f) * 7f;
            float driftY = (float) Math.cos(menuTime * 0.14f) * 5f;
            float size = 245f;
            Rectangle src = new Rectangle().x(0).y(0).width(mainPlanet.width()).height(mainPlanet.height());
            Rectangle dst = new Rectangle().x(395f + driftX).y(92f + driftY).width(size).height(size);
            DrawTexturePro(mainPlanet, src, dst, new Vector2().x(0).y(0), 0,
                    new Color().r((byte) 255).g((byte) 255).b((byte) 255).a((byte) 205));
        }

        // Smaller distant planet adds depth without occupying the play area.
        if (distantPlanet != null) {
            float driftX = (float) Math.sin(menuTime * 0.12f + 1.7f) * 4f;
            float driftY = (float) Math.cos(menuTime * 0.10f + 1.7f) * 3f;
            float size = 92f;
            Rectangle src = new Rectangle().x(0).y(0).width(distantPlanet.width()).height(distantPlanet.height());
            Rectangle dst = new Rectangle().x(28f + driftX).y(515f + driftY).width(size).height(size);
            DrawTexturePro(distantPlanet, src, dst, new Vector2().x(0).y(0), 0,
                    new Color().r((byte) 255).g((byte) 255).b((byte) 255).a((byte) 150));
        }
    }

    private Color stageTint() {
        switch ((stage - 1) % 5) {
            case 1:
                return new Color().r((byte) 100).g((byte) 150).b((byte) 255).a((byte) 255);
            case 2:
                return new Color().r((byte) 255).g((byte) 185).b((byte) 155).a((byte) 255);
            case 3:
                return new Color().r((byte) 190).g((byte) 145).b((byte) 255).a((byte) 255);
            case 4:
                return new Color().r((byte) 255).g((byte) 210).b((byte) 130).a((byte) 255);
            default:
                return WHITE;
        }
    }

    private void panel(int x, int y, int w, int h) {
        DrawRectangleRounded(new Rectangle().x(x).y(y).width(w).height(h), 0.08f, 8,
                new Color().r((byte) 5).g((byte) 13).b((byte) 34).a((byte) 225));
        DrawRectangleRoundedLinesEx(new Rectangle().x(x).y(y).width(w).height(h), 0.08f, 8, 1.5f,
                new Color().r((byte) 40).g((byte) 190).b((byte) 255).a((byte) 190));
    }

    private void title(String sub) {
        final String gameTitle = "SPACE WARS";
        final int titleSize = 46;
        final int titleWidth = MeasureText(gameTitle, titleSize);
        DrawText(gameTitle, (W - titleWidth) / 2, 65, titleSize, BLUE);

        final String subtitle = "ULTIMATE EDITION  //  " + sub;
        final int subtitleWidth = MeasureText(subtitle, 13);
        DrawText(subtitle, (W - subtitleWidth) / 2, 110, 13,
                new Color().r((byte) 170).g((byte) 205).b((byte) 235).a((byte) 255));
    }

    private boolean button(String text, int x, int y, int w, int h) {
        Vector2 m = getVirtualMousePosition();
        boolean over = m.x() >= x && m.x() <= x + w && m.y() >= y && m.y() <= y + h;
        Color fill = over ? new Color().r((byte) 18).g((byte) 95).b((byte) 140).a((byte) 245)
                : new Color().r((byte) 9).g((byte) 35).b((byte) 67).a((byte) 235);
        DrawRectangleRounded(new Rectangle().x(x).y(y).width(w).height(h), 0.18f, 8, fill);
        DrawRectangleRoundedLinesEx(new Rectangle().x(x).y(y).width(w).height(h), 0.18f, 8, 1.5f,
                over ? SKYBLUE : new Color().r((byte) 50).g((byte) 125).b((byte) 170).a((byte) 255));
        int tw = MeasureText(text, 19);
        DrawText(text, x + (w - tw) / 2, y + (h - 19) / 2, 19, WHITE);
        if (over && IsMouseButtonPressed(MOUSE_BUTTON_LEFT)) {
            audio.play("click");
            return true;
        }
        return false;
    }

    private void drawMenu() {
        title("DEEP SPACE COMBAT");

        Texture playerTexture = tex.get("player");
        if (playerTexture != null) {
            DrawTexturePro(
                    playerTexture,
                    new Rectangle().x(0).y(0).width(playerTexture.width()).height(playerTexture.height()),
                    new Rectangle().x(220).y(135).width(160).height(180),
                    new Vector2().x(0).y(0), 0, WHITE);
        }

        // Compact, raised menu container so every button remains visible.
        panel(65, 330, 470, 435);
        String pilotLabel = user == null ? "GUEST PILOT" : "PILOT  /  " + user.name.toUpperCase();
        DrawText(pilotLabel, 220, 350, 15, user == null ? LIGHTGRAY : SKYBLUE);

        if (button("PLAY MISSION", 125, 374, 350, 42)) {
            if (user == null) {
                notice = "Register or login before playing.";
                noticeKind = "bad";
            } else {
                newRun();
            }
        }

        if (button("LEADERBOARD", 125, 420, 350, 38)) {
            screen = Screen.LEADERBOARD;
        }
        if (button("SHIP UPGRADE SHOP", 125, 464, 350, 38)) {
            if (user == null) {
                notice = "Login to use the shop.";
                noticeKind = "bad";
            } else {
                screen = Screen.SHOP;
            }
        }

        if (button("SETTINGS", 125, 508, 165, 38)) {
            draftMusic = db.musicVolume;
            draftSfx = db.sfxVolume;
            draftShake = db.screenShake;
            screen = Screen.SETTINGS;
        }
        if (button("PILOT PROFILE", 310, 508, 165, 38)) {
            screen = user == null ? Screen.LOGIN : Screen.PROFILE;
        }

        if (button("INVENTORY", 125, 552, 165, 36)) {
            screen = Screen.INVENTORY;
        }
        if (button("MISSIONS", 310, 552, 165, 36)) {
            screen = Screen.MISSIONS;
        }
        if (button("BOSS GALLERY", 125, 594, 165, 36)) {
            screen = Screen.BOSS_GALLERY;
        }
        if (button("ABOUT", 310, 594, 165, 36)) {
            screen = Screen.ABOUT;
        }
        if (button("DAILY REWARD", 205, 638, 190, 38)) {
            notice = "";
            screen = Screen.DAILY_REWARD;
        }

        if (button("LOG OUT", 205, 682, 190, 38)) {
            user = null;
            screen = Screen.REGISTER;
            usernameInput = passwordInput = confirmInput = recoveryInput = "";
            notice = "";
            usernameFocus = true;
            passwordFocus = confirmFocus = recoveryFocus = false;
        }
    }

    private void drawAccount() {
        Texture playerTexture = tex.get("player");
        if (playerTexture != null) {
            DrawTexturePro(
                    playerTexture,
                    new Rectangle().x(0).y(0).width(playerTexture.width()).height(playerTexture.height()),
                    new Rectangle().x(250).y(135).width(90).height(120),
                    new Vector2().x(0).y(0), 0, WHITE);

        }
        title(screen == Screen.LOGIN ? "PILOT LOGIN"
                : screen == Screen.REGISTER ? "NEW PILOT REGISTRATION" : "ACCOUNT RECOVERY");
        // Compact account panel: all controls stay inside the 600x900 game window.
        panel(48, 245, 504, 570);
        DrawText(
                screen == Screen.LOGIN ? "ACCESS YOUR FLIGHT RECORD"
                        : screen == Screen.REGISTER ? "CREATE YOUR PILOT ID" : "VERIFY AND RESET PASSWORD",
                82, 278, 16, SKYBLUE);
        DrawText("USERNAME", 82, 325, 12, LIGHTGRAY);
        inputBox(usernameInput, 82, 350, 436, 42, usernameFocus);
        if (screen == Screen.LOGIN) {
            DrawText("PASSWORD (6+ CHARACTERS)", 82, 420, 12, LIGHTGRAY);
            inputBox(passwordVisible ? passwordInput : "*".repeat(passwordInput.length()), 82, 445, 350, 42,
                    passwordFocus);
            drawPasswordEye("eyeShow", "eyeHide", passwordVisible, 440, 445);
            if (eyeClicked(440, 445, 78, 42))
                passwordVisible = !passwordVisible;
            if (button("LOGIN", 82, 515, 436, 44))
                submitAccount();
            if (button("FORGOT PASSWORD?", 190, 570, 240, 34)) {
                screen = Screen.FORGOT;
                passwordInput = "";
                confirmInput = "";
                recoveryInput = "";
                notice = "";
                usernameFocus = true;
            }
            DrawText("DON'T HAVE AN ACCOUNT?", 110, 625, 13, LIGHTGRAY);
            if (button("REGISTER", 345, 612, 155, 36)) {
                screen = Screen.REGISTER;
                confirmInput = "";
                recoveryInput = "";
                notice = "";
                usernameFocus = true;
            }
        } else if (screen == Screen.REGISTER) {
            DrawText("PASSWORD (6+ CHARACTERS)", 82, 405, 12, LIGHTGRAY);
            inputBox(ResPasswordVisible ? passwordInput : "*".repeat(passwordInput.length()), 82, 430, 350, 42,
                    passwordFocus);
            drawPasswordEye("eyeShow", "eyeHide", ResPasswordVisible, 440, 430);
            if (eyeClicked(440, 430, 78, 42))
                ResPasswordVisible = !ResPasswordVisible;

            DrawText("CONFIRM PASSWORD", 82, 485, 12, LIGHTGRAY);
            inputBox(confirmPasswordVisible ? confirmInput : "*".repeat(confirmInput.length()), 82, 505, 350, 42,
                    confirmFocus);
            drawPasswordEye("eyeShow", "eyeHide", confirmPasswordVisible, 440, 505);
            if (eyeClicked(440, 505, 78, 42))
                confirmPasswordVisible = !confirmPasswordVisible;
            if (!confirmInput.isEmpty())
                DrawText(passwordInput.equals(confirmInput) ? "PASSWORDS MATCH" : "PASSWORDS DO NOT MATCH", 82, 552, 11,
                        passwordInput.equals(confirmInput) ? GREEN : RED);
            DrawText("RECOVERY PIN (4+ CHARACTERS)", 82, 580, 12, LIGHTGRAY);
            inputBox(recoveryFocusVisible ? recoveryInput : "*".repeat(recoveryInput.length()), 82, 600, 350, 42, recoveryFocus);
                drawPasswordEye("eyeShow", "eyeHide", recoveryFocusVisible, 440, 600);
                if (eyeClicked(440, 600, 78, 42))
                recoveryFocusVisible = !recoveryFocusVisible;
            
            if (button("CREATE ACCOUNT", 82, 665, 436, 44))
                submitAccount();
            
            DrawText("ALREADY HAVE AN ACCOUNT?", 110, 730, 13, LIGHTGRAY);
            if (button("LOGIN", 345, 715, 155, 36)) {
                screen = Screen.LOGIN;
                confirmInput = "";
                notice = "";
                usernameFocus = true;
            }
        } else {
            // Recovery screen: use generous vertical gaps so labels never touch input
            // boxes.
            DrawText("RECOVERY PIN", 82, 405, 12, LIGHTGRAY);
            inputBox(recoveryInput, 82, 435, 436, 42, recoveryFocus);
            DrawText("NEW PASSWORD (6+ CHARACTERS)", 82, 495, 12, LIGHTGRAY);
            inputBox(passwordVisible ? passwordInput : "*".repeat(passwordInput.length()), 82, 520, 436, 42,
                    passwordFocus);
            DrawText("CONFIRM NEW PASSWORD", 82, 580, 12, LIGHTGRAY);
            inputBox("*".repeat(confirmInput.length()), 82, 605, 436, 42, confirmFocus);
            if (!confirmInput.isEmpty())
                DrawText(passwordInput.equals(confirmInput) ? "PASSWORDS MATCH" : "PASSWORDS DO NOT MATCH", 82, 655, 11,
                        passwordInput.equals(confirmInput) ? GREEN : RED);
            if (button("RESET PASSWORD", 82, 680, 436, 44))
                submitAccount();
            if (button("BACK TO LOGIN", 190, 735, 240, 36)) {
                screen = Screen.LOGIN;
                notice = "";
                passwordInput = "";
                confirmInput = "";
                recoveryInput = "";
                usernameFocus = true;
            }
        }
        if (!notice.isEmpty())
            DrawText(notice, 82, screen == Screen.FORGOT ? 785 : 755, 12, noticeKind.equals("bad") ? RED : GREEN);
    }

    private void drawPasswordEye(String showKey, String hideKey, boolean visible, int x, int y) {
        Texture icon = tex.get(visible ? hideKey : showKey);
        DrawRectangleRounded(new Rectangle().x(x).y(y).width(78).height(42), 0.12f, 6,
                new Color().r((byte) 2).g((byte) 8).b((byte) 23).a((byte) 255));
        DrawRectangleRoundedLinesEx(new Rectangle().x(x).y(y).width(78).height(42), 0.12f, 6, 1, SKYBLUE);
        if (icon != null)
            DrawTexturePro(icon, new Rectangle().x(0).y(0).width(icon.width()).height(icon.height()),
                    new Rectangle().x(x + 19).y(y + 8).width(40).height(26), new Vector2().x(0).y(0), 0, WHITE);
    }

    private boolean eyeClicked(int x, int y, int w, int h) {
        Vector2 m = getVirtualMousePosition();
        boolean over = m.x() >= x && m.x() <= x + w && m.y() >= y && m.y() <= y + h;
        if (over && IsMouseButtonPressed(MOUSE_BUTTON_LEFT)) {
            audio.play("click");
            return true;
        }
        return false;
    }

    private void inputBox(String value, int x, int y, int w, int h, boolean focus) {
        DrawRectangleRounded(new Rectangle().x(x).y(y).width(w).height(h), 0.12f, 6,
                new Color().r((byte) 2).g((byte) 8).b((byte) 23).a((byte) 255));
        DrawRectangleRoundedLinesEx(new Rectangle().x(x).y(y).width(w).height(h), 0.12f, 6, focus ? 2 : 1,
                focus ? SKYBLUE : GRAY);
        DrawText(value + (focus && ((int) (menuTime * 2) % 2 == 0) ? "|" : ""), x + 14, y + 14, 19, WHITE);
    }

    private void drawGame() {
        int ox = shake > 0 ? random.nextInt((int) shake * 2 + 1) - (int) shake : 0;
        for (Enemy e : enemies) {
            drawEnemy(e, ox);
            if (e.hp > 1) {
                DrawRectangle((int) e.x - 18, (int) e.y + 23, 36, 4, DARKGRAY);
                DrawRectangle((int) e.x - 18, (int) e.y + 23, (int) (36f * e.hp / e.maxHp), 4, ORANGE);
            }
        }
        for (Shot s : shots) {
            if (s.player)
                drawSprite("bullet", s.x + ox, s.y, 0.15f);
            else
                DrawCircle((int) s.x, (int) s.y, 7, RED);
        }
        for (Drop d : drops) {
            Color[] powerColors = { VIOLET, SKYBLUE, GOLD, SKYBLUE, ORANGE, VIOLET };
            Color c = powerColors[Math.max(0, Math.min(powerColors.length - 1, d.type))];
            Texture pt = tex.get("power" + d.type);
            if (pt != null)
                DrawTexturePro(pt, new Rectangle().x(0).y(0).width(pt.width()).height(pt.height()),
                        new Rectangle().x(d.x - 18).y(d.y - 18).width(36).height(36), new Vector2().x(0).y(0), 0,
                        WHITE);
            else {
                DrawCircle((int) d.x, (int) d.y, 13, c);
                DrawText(new String[] { "+", "3", "5", "S", "W", "R" }[d.type],
                        (int) d.x - 5, (int) d.y - 7, 14, BLACK);
            }
        }
        if (bossActive) {
            drawBossSprite("boss" + ((stage - 1) % 5), bossX + ox, 170);
            DrawRectangle(65, 35, 470, 13, new Color().r((byte) 45).g((byte) 20).b((byte) 30).a((byte) 255));
            DrawRectangle(65, 35, (int) (470f * bossHP / bossMaxHP), 13, RED);
            DrawRectangleLinesEx(new Rectangle().x(65).y(35).width(470).height(13), 1, WHITE);
            DrawText("SECTOR BOSS  //  PHASE " + bossPhase, 205, 13, 13, RED);
        }
        for (Shot s : enemyShots) {
            Color core = new Color().r((byte) 255).g((byte) (65 + ((stage * 37) % 110))).b((byte) 150).a((byte) 255);
            DrawCircle((int) s.x, (int) s.y, 13, Fade(core, .20f));
            DrawCircle((int) s.x, (int) s.y, 9, Fade(core, .55f));
            DrawCircle((int) s.x, (int) s.y, 5, WHITE);
            DrawCircleLines((int) s.x, (int) s.y, 10, Fade(core, .85f));
        }
        for (Blast b : blasts) {
            float progress = b.time / b.life;
            float r = 18 + 80 * progress;
            Texture ex = tex.get("explosion");
            if (ex != null) {
                float size = 38 + 100 * progress;
                DrawTexturePro(ex, new Rectangle().x(0).y(0).width(ex.width()).height(ex.height()),
                        new Rectangle().x(b.x - size / 2).y(b.y - size / 2).width(size).height(size),
                        new Vector2().x(0).y(0), 0, Fade(WHITE, Math.max(0, 1 - progress)));
            }
            DrawCircle((int) b.x, (int) b.y, r, Fade(ORANGE, Math.max(0, 1 - progress) * 0.28f));
            DrawCircle((int) b.x, (int) b.y, r * 0.55f, Fade(YELLOW, Math.max(0, 1 - progress) * 0.25f));
        }
        if (wingmanTimer > 0) {
    int wingOffset = (int) (Math.sin(menuTime * 5f) * 7f);

    drawPowerupWingman(0, playerX - 48 + ox, playerY + wingOffset - 12);
    drawPowerupWingman(0, playerX + 48 + ox, playerY + wingOffset - 12);
}
        int equippedShip = user == null ? 0 : parseShip(user.equippedShip);
        drawTurboTrail(playerX + ox, playerY, equippedShip);
        drawEquippedShip(equippedShip, playerX + ox, playerY);
        if (shield) {
            DrawCircleLines(playerX, playerY, 47, SKYBLUE);
            DrawCircleLines(playerX, playerY, 51, Fade(SKYBLUE, 0.5f));
        }
        panel(12, 12, 190, 92);
        DrawText("HULL  " + hp + " / " + maxHp(), 25, 24, 18, hp < 35 ? RED : GREEN);
        DrawRectangle(25, 52, 160, 10, DARKGRAY);
        DrawRectangle(25, 52, (int) (160f * hp / maxHp()), 10, hp < 35 ? RED : GREEN);
        DrawText("SCORE  " + score, 25, 73, 17, YELLOW);
        DrawText("COMBO x" + combo, 25, 91, 12, SKYBLUE);
        panel(398, 12, 190, 92);
        DrawText("STAGE  " + stage, 415, 24, 18, SKYBLUE);
        DrawText("KILLS  " + runKills, 415, 51, 15, WHITE);
        DrawText("COINS  " + coinsRun, 415, 75, 15, GOLD);
        DrawText("FPS " + (int) GetFPS() + "  OBJ " + (enemies.size() + shots.size() + enemyShots.size()), 415, 91, 10,
                LIGHTGRAY);
        if (bannerTimer > 0) {
            DrawRectangle(0, 390, W, 72, new Color().r((byte) 3).g((byte) 10).b((byte) 28).a((byte) 210));
            int tw = MeasureText(banner, 26);
            DrawText(banner, (W - tw) / 2, 414, 26, SKYBLUE);
        }
       
    }

    private void drawEnemy(Enemy e, int ox) {
        Color[] shades = {
                WHITE, new Color().r((byte) 100).g((byte) 220).b((byte) 255).a((byte) 255),
                new Color().r((byte) 255).g((byte) 170).b((byte) 90).a((byte) 255),
                new Color().r((byte) 255).g((byte) 80).b((byte) 115).a((byte) 255),
                new Color().r((byte) 190).g((byte) 115).b((byte) 255).a((byte) 255)
        };
        String[] keys = {
                "enemy0", "enemy1", "enemy2", "enemy3", "enemy4", "enemy5", "enemy6", "enemy7",
                "enemy8", "enemy9", "enemy10"
        };
        Texture t = tex.get(keys[Math.max(0, Math.min(keys.length - 1, e.type))]);
        if (t == null)
            t = tex.get("enemy");
        if (t == null) {
            DrawCircle((int) e.x + ox, (int) e.y, 24, shades[Math.min(4, e.type)]);
            return;
        }
        float targetWidth = e.type == 4 || e.type == 5 ? 66f : e.type == 7 ? 58f : 54f;
        float w = targetWidth;
        float h = t.height() * (w / t.width());
        DrawTexturePro(t, new Rectangle().x(0).y(0).width(t.width()).height(t.height()),
                new Rectangle().x(e.x + ox - w / 2).y(e.y - h / 2).width(w).height(h),
                new Vector2().x(0).y(0), 0, enemyTint(e.type));
    }

    private void drawTurboTrail(float x, float y, int ship) {
        float pulse = 0.72f + (float) Math.sin(menuTime * 22) * 0.22f;

        float[] shipWidths = {
                70f, 70f, 70f, 70f, 70f, 70f, 70f
        };

        int index = Math.max(0, Math.min(shipWidths.length - 1, ship));
        float scale = (shipWidths[index] / 70f) * 1.15f;

        float length = (ship == 2 ? 58f : ship == 6 ? 38f : ship == 1 ? 31f : 40f) * scale;
        if (ship >= 1 && ship <= 6) {

            int[] turboOffsetsX;
            int[] turboOffsetsY;

            switch (ship) {
                case 1:
                    turboOffsetsX = new int[] { -12, 12 };
                    turboOffsetsY = new int[] { 16, 16 };
                    break;

                case 2:
                    turboOffsetsX = new int[] { -12, 0, 12 };
                    turboOffsetsY = new int[] { 10, 16, 10 };
                    break;

                case 3:
                    turboOffsetsX = new int[] { -16, 16 };
                    turboOffsetsY = new int[] { 19, 19 };
                    break;

                case 4:
                    turboOffsetsX = new int[] { -17, 0, 17 };
                    turboOffsetsY = new int[] { 10, 17, 10 };
                    break;

                case 5:
                    turboOffsetsX = new int[] { -14, -7, 0, 7, 14 };
                    turboOffsetsY = new int[] { 5, 8, 16, 8, 5 };
                    break;

                default:
                    turboOffsetsX = new int[] { -19, -7, 0, 7, 19 };
                    turboOffsetsY = new int[] { 5, 9, 18, 9, 5 };
                    break;


            }

            for (int i = 0; i < turboOffsetsX.length; i++) {

                float tx = x + turboOffsetsX[i] * scale;
                float ty = y + turboOffsetsY[i] * scale;

                DrawTriangle(
                        new Vector2().x(tx - 6 * scale).y(ty),
                        new Vector2().x(tx).y(ty + length * pulse),
                        new Vector2().x(tx + 6 * scale).y(ty),
                        Fade(SKYBLUE, 0.82f));

                DrawTriangle(
                        new Vector2().x(tx - 2 * scale).y(ty - 2 * scale),
                        new Vector2().x(tx).y(ty - 2 * scale + length * 0.72f * pulse),
                        new Vector2().x(tx + 2 * scale).y(ty - 2 * scale),
                        Fade(GOLD, 0.95f));
            }
        
        }
    }

    private void drawBossSprite(String key, float cx, float cy) {
        Texture t = tex.get(key);
        if (t == null)
            return;
        float w = Math.min(250f, t.width() * 0.72f);
        float h = t.height() * (w / t.width());
        DrawTexturePro(t, new Rectangle().x(0).y(0).width(t.width()).height(t.height()),
                new Rectangle().x(cx - w / 2).y(cy - h / 2).width(w).height(h),
                new Vector2().x(0).y(0), 0, WHITE);
    }

    private void drawSprite(String key, float cx, float cy, float scale) {
        drawSprite(key, cx, cy, scale, WHITE);
    }

    private void drawSprite(String key, float cx, float cy, float scale, Color tint) {
        Texture t = tex.get(key);

        if (t == null)
            return;

        float w = Math.min(100f, t.width() * scale);
        float h = t.height() * (w / t.width());

        DrawTexturePro(
                t,
                new Rectangle().x(0).y(0).width(t.width()).height(t.height()),
                new Rectangle().x(cx - w / 2).y(cy - h / 2).width(w).height(h),
                new Vector2().x(0).y(0),
                0,
                tint);
    }

    private void drawEquippedShip(int ship, float cx, float cy) {
        Texture t = tex.get("plane" + ship);

        if (t == null)
            return;

        float[] shipWidths = {
                70f, 70f, 75f, 75f, 75f, 75f, 75f
        };

        int index = Math.max(0, Math.min(shipWidths.length - 1, ship));
        float w = shipWidths[index];
        float h = t.height() * (w / t.width());

        DrawTexturePro(
                t,
                new Rectangle().x(0).y(0).width(t.width()).height(t.height()),
                new Rectangle().x(cx - w / 2).y(cy - h / 2).width(w).height(h),
                new Vector2().x(0).y(0),
                0,
                shipTint(ship));
    }
    private void drawPowerupWingman(int ship, float cx, float cy) {
    Texture t = tex.get("plane" + ship);

    if (t == null)
        return;

    float w = 38f;
    float h = t.height() * (w / t.width());

    DrawTexturePro(
            t,
            new Rectangle().x(0).y(0).width(t.width()).height(t.height()),
            new Rectangle().x(cx - w / 2).y(cy - h / 2).width(w).height(h),
            new Vector2().x(0).y(0),
            0,
            shipTint(ship));
}

    private void drawPause() {
        DrawRectangle(0, 0, W, H, new Color().r((byte) 0).g((byte) 4).b((byte) 18).a((byte) 185));
        panel(85, 300, 430, 310);
        DrawText("MISSION PAUSED", 165, 335, 32, SKYBLUE);
        if (button("RESUME", 145, 405, 310, 48))
            screen = Screen.PLAYING;
        if (button("SETTINGS", 145, 465, 310, 44)) {
            draftMusic = db.musicVolume;
            draftSfx = db.sfxVolume;
            draftShake = db.screenShake;
            screen = Screen.SETTINGS;
        }
        if (button("MAIN MENU", 145, 520, 310, 44)) {
            screen = Screen.MENU;
        }
    }

    private void drawGameOver() {
        sectorColorChanged = false;

        DrawRectangle(0, 0, W, H, new Color().r((byte) 0).g((byte) 3).b((byte) 15).a((byte) 205));
        panel(65, 285, 470, 365);
        DrawText("MISSION FAILED", 151, 320, 34, RED);
        DrawText("FINAL SCORE   " + score, 182, 385, 22, WHITE);
        DrawText("ENEMIES DESTROYED   " + runKills, 195, 425, 16, LIGHTGRAY);
        DrawText("BOSSES DEFEATED   " + runBosses, 208, 455, 16, LIGHTGRAY);
        DrawText("COINS EARNED   " + coinsRun, 215, 490, 18, GOLD);
        if (button("RETRY MISSION", 125, 535, 350, 44))
            newRun();
        if (button("MAIN MENU", 125, 588, 350, 44))
            screen = Screen.MENU;
    }

    private void drawLeaderboard() {
        title("GLOBAL PILOT RANKING");
        panel(38, 220, 524, 610);
        DrawText("RANK", 68, 270, 13, SKYBLUE);
        DrawText("PILOT", 180, 270, 13, SKYBLUE);
        DrawText("BEST SCORE", 405, 270, 13, SKYBLUE);
        List<DataStore.User> list = db.ranking();
        for (int i = 0; i < Math.min(10, list.size()); i++) {
            DataStore.User u = list.get(i);
            int y = 310 + i * 48;
            Color medal = i == 0 ? GOLD : i == 1 ? LIGHTGRAY : i == 2 ? ORANGE : Fade(SKYBLUE, .35f);
            if (i < 3) {
                DrawCircle(95, y + 12, 17, medal);
                DrawCircleLines(95, y + 12, 17, WHITE);
                DrawText(i == 0 ? "1" : i == 1 ? "2" : "3", 90, y + 4, 16, BLACK);
            } else
                DrawText(String.format("%02d", i + 1), 83, y + 4, 16, LIGHTGRAY);
            // Avatar cache: use saved account image if present, otherwise a simple initials
            // badge.
            String safe = u.name.replaceAll("[^A-Za-z0-9_]", "_");
            Path avatarPath = Paths.get("data", "profiles", safe + ".png");
            Texture avatar = leaderboardAvatars.get(u.name);
            if (avatar == null && Files.exists(avatarPath))
                try {
                    avatar = LoadTexture(avatarPath.toString());
                    leaderboardAvatars.put(u.name, avatar);
                } catch (Throwable ex) {
                    ErrorLogger.log("Leaderboard avatar", ex);
                }
            if (avatar != null) {
                DrawTexturePro(avatar, new Rectangle().x(0).y(0).width(avatar.width()).height(avatar.height()),
                        new Rectangle().x(145).y(y - 4).width(34).height(34), new Vector2().x(0).y(0), 0, WHITE);
            } else {
                DrawCircle(162, y + 12, 17, Fade(SKYBLUE, .35f));
                String initials = u.name.length() > 1 ? u.name.substring(0, 2).toUpperCase() : u.name.toUpperCase();
                DrawText(initials, 151, y + 5, 13, WHITE);
            }
            DrawText(u.name, 195, y + 5, 16, WHITE);
            DrawText("" + u.best, 405, y + 5, 16, i < 3 ? GOLD : YELLOW);
            DrawRectangleLines(65, y + 39, 470, 1, Fade(LIGHTGRAY, .15f));
        }
        if (list.isEmpty())
            DrawText("NO PILOTS REGISTERED YET", 155, 430, 18, LIGHTGRAY);
        if (button("BACK TO MENU", 200, 835, 200, 38))
            screen = Screen.MENU;
    }

    private void drawSettings() {
        title("SYSTEM CONFIGURATION");
        panel(65, 310, 470, 390);
        DrawText("MUSIC VOLUME", 115, 365, 18, WHITE);
        slider("music", 115, 405, 365, draftMusic);
        DrawText("SOUND EFFECTS", 115, 475, 18, WHITE);
        slider("sfx", 115, 515, 365, draftSfx);
        DrawText("SCREEN SHAKE", 115, 580, 18, WHITE);
        if (button(draftShake ? "ON" : "OFF", 375, 570, 100, 38))
            draftShake = !draftShake;
        DrawText("Difficulty: HARDCORE", 115, 635, 16, RED);
        if (button("SAVE SETTINGS", 145, 725, 310, 45)) {
            db.musicVolume = draftMusic;
            db.sfxVolume = draftSfx;
            db.screenShake = draftShake;
            db.saveSettings();
            audio.setVolume(db.sfxVolume);
            audio.setMusicVolume(db.musicVolume);
            notice = "SETTINGS SAVED";
            screen = Screen.MENU;
        }
        if (button("CANCEL / BACK", 145, 785, 310, 42)) {
            draftMusic = db.musicVolume;
            draftSfx = db.sfxVolume;
            draftShake = db.screenShake;
            screen = Screen.MENU;
        }
    }

    private void slider(String key, int x, int y, int w, float value) {
        DrawRectangle(x, y, w, 8, DARKGRAY);
        DrawRectangle(x, y, (int) (w * value), 8, SKYBLUE);
        DrawCircle(x + (int) (w * value), y + 4, 10, WHITE);
        Vector2 m = getVirtualMousePosition();
        if (IsMouseButtonDown(MOUSE_BUTTON_LEFT) && m.x() >= x && m.x() <= x + w && Math.abs(m.y() - (y + 4)) < 24) {
            float v = DataStore.clamp((m.x() - x) / w, 0, 1);
            if (key.equals("music")) {
                draftMusic = v;
            } else {
                draftSfx = v;
            }
        }
    }

    private void drawAbout() {
        title("ABOUT SPACE WARS");
        panel(55, 180, 490, 600);
        DrawText("ABOUT & DEVELOPER", 195, 200, 20, SKYBLUE);
        String[] lines = {
                "A Java-powered arcade space shooter.", "Built with Raylib / Jaylib 6.2.0.",
                "Pilot your ship through five hostile sectors.", "Defeat evolving bosses and survive hardcore waves.",
                "Earn coins, upgrade your ship and climb the ranking.", "", "CONTROLS", "WASD / ARROW KEYS  -  Move",
                "Automatic fire  -  Shoot", "P / ESC  -  Pause or resume", "F11  -  Toggle fullscreen", "",
                "DEVELOPED BY", "", "RASSEL L. BIOC - Developer & Project Manager", "Cresanto L. Suan - Developer",
                "Lorenz M. Perez - Project Maneger", "Eric Colonia - Tester", "Ike Gutierrez - Tester", "John Brain Mendoza - Tester"
        };
        int y = 240;
        for (String s : lines) {
            DrawText(s, 95, y, 15, WHITE);
            y += 25;
        }
        if (button("BACK TO MENU", 200, 800, 200, 38))
            screen = Screen.MENU;
    }

    private Path profilePath() {
        String safe = user.name.replaceAll("[^A-Za-z0-9_]", "_");
        return Paths.get("data", "profiles", safe + ".png");
    }

    private void loadProfileTexture() {
        if (user == null)
            return;
        Path path = profilePath();
        if (Files.exists(path) && profileTexture == null) {
            try {
                profileTexture = LoadTexture(path.toString());
            } catch (Throwable ex) {
                ErrorLogger.log("Profile image load", ex);
            }
        }
    }

    private void chooseProfileImage() {
        if (user == null || GraphicsEnvironment.isHeadless())
            return;
        try {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Choose Pilot Profile Image");
            chooser.setFileFilter(new FileNameExtensionFilter("Image files (PNG, JPG, JPEG)", "png", "jpg", "jpeg"));
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                Path selected = chooser.getSelectedFile().toPath();
                Path dest = profilePath();
                Files.createDirectories(dest.getParent());
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(selected.toFile());
                if (image == null) {
                    notice = "UNSUPPORTED IMAGE";
                    noticeKind = "bad";
                    return;
                }
                javax.imageio.ImageIO.write(image, "png", dest.toFile());
                if (profileTexture != null) {
                    UnloadTexture(profileTexture);
                    profileTexture = null;
                }
                loadProfileTexture();
                notice = "PROFILE IMAGE SAVED";
                noticeKind = "good";
            }
        } catch (Exception ex) {
            ErrorLogger.log("Profile image selection", ex);
            notice = "PROFILE IMAGE FAILED";
            noticeKind = "bad";
        }
    }

    private void drawProfile() {
        title("PILOT PROFILE  //  ACHIEVEMENTS");
        panel(42, 225, 516, 560);
        if (user != null) {
            loadProfileTexture();
            if (profileTexture != null)
                DrawTexturePro(profileTexture,
                        new Rectangle().x(0).y(0).width(profileTexture.width()).height(profileTexture.height()),
                        new Rectangle().x(90).y(285).width(100).height(100), new Vector2().x(0).y(0), 0, WHITE);
            else
                DrawCircle((int) 140, (int) 335, 48, Fade(SKYBLUE, 0.35f));
            if (button("UPLOAD PROFILE IMAGE", 215, 300, 265, 42))
                chooseProfileImage();
            int pilotLevel = pilotLevel();
            DrawText("PILOT: " + user.name, 215, 355, 20, SKYBLUE);
            DrawText("PILOT LEVEL  " + pilotLevel + "  //  BOSS DEFEATS: " + user.bosses, 215, 385, 14, GOLD);
            DrawText("BEST SCORE  " + user.best, 95, 430, 16, WHITE);
            DrawText("TOTAL KILLS  " + user.kills, 95, 460, 16, WHITE);
            DrawText("BOSSES DEFEATED  " + user.bosses, 95, 490, 16, WHITE);
            DrawText("GAMES PLAYED  " + user.games, 95, 520, 16, WHITE);
            DrawText("HIGHEST SECTOR  " + user.highestStage, 95, 550, 16, WHITE);
            DrawText("ACHIEVEMENTS", 95, 590, 18, SKYBLUE);
            String[] names = {
                    "FIRST BLOOD  -  1 enemy destroyed", "ACE PILOT  -  100 enemies destroyed",
                    "BOSS BREAKER  -  defeat a boss", "SECTOR VETERAN  -  reach sector 5",
                    "LEGEND  -  score 25,000 points"
            };
            boolean[] ok = {
                    user.kills >= 1, user.kills >= 100, user.bosses >= 1, user.highestStage >= 5, user.best >= 25000
            };
            int y = 625;
            for (int i = 0; i < names.length; i++) {
                DrawText((ok[i] ? "[UNLOCKED] " : "[LOCKED] ") + names[i], 95, y, 12, ok[i] ? GREEN : GRAY);
                y += 27;
            }
        }
        if (button("BACK TO MENU", 200, 800, 200, 38))
            screen = Screen.MENU;
    }

    private Color shipTint(int i) {
        Color[] c = { WHITE, new Color().r((byte) 180).g((byte) 255).b((byte) 205).a((byte) 255),
                new Color().r((byte) 110).g((byte) 220).b((byte) 255).a((byte) 255),
                new Color().r((byte) 220).g((byte) 170).b((byte) 255).a((byte) 255),
                new Color().r((byte) 255).g((byte) 215).b((byte) 150).a((byte) 255),
                new Color().r((byte) 220).g((byte) 245).b((byte) 255).a((byte) 255),
                new Color().r((byte) 255).g((byte) 165).b((byte) 245).a((byte) 255) };
        return c[Math.max(0, Math.min(c.length - 1, i))];
    }

    private Color enemyTint(int i) {
        Color[] c = { new Color().r((byte) 180).g((byte) 255).b((byte) 205).a((byte) 255),
                new Color().r((byte) 205).g((byte) 235).b((byte) 255).a((byte) 255),
                new Color().r((byte) 220).g((byte) 170).b((byte) 255).a((byte) 255),
                new Color().r((byte) 255).g((byte) 220).b((byte) 170).a((byte) 255),
                new Color().r((byte) 255).g((byte) 175).b((byte) 220).a((byte) 255),
                new Color().r((byte) 225).g((byte) 255).b((byte) 255).a((byte) 255),
                new Color().r((byte) 220).g((byte) 255).b((byte) 170).a((byte) 255),
                new Color().r((byte) 175).g((byte) 220).b((byte) 255).a((byte) 255) };
        return c[Math.max(0, Math.min(c.length - 1, i))];
    }

    private void drawShop() {
        title("HANGAR  //  AIRCRAFT STORE");
        panel(28, 225, 544, 620);
        if (user == null) {
            DrawText("LOGIN REQUIRED", 190, 390, 22, RED);
        } else {
            int level = pilotLevel();
            DrawText("PILOT: " + user.name + "   LEVEL: " + level, 58, 270, 14, SKYBLUE);
            DrawText("GOLD: " + user.coins, 390, 270, 14, GOLD);
            DrawRectangleLines(48, 294, 504, 1, Fade(SKYBLUE, .45f));
            for (int i = 0; i < SHIP_NAMES.length; i++) {
                int y = 315 + i * 72;
                Texture t = tex.get("plane" + i);
                if (t != null) {
                    float w = 50f;
                    float h = t.height() * (w / t.width());
                    DrawTexturePro(t, new Rectangle().x(0).y(0).width(t.width()).height(t.height()),
                            new Rectangle().x(58).y(y).width(w).height(Math.min(54, h)),
                            new Vector2().x(0).y(0), 0, shipTint(i));
                }
                DrawText(SHIP_NAMES[i], 120, y + 3, 13, WHITE);
                String stat = i == 0 ? "BALANCED / STARTER"
                        : i == 2 ? "TRIPLE TURBO / HIGH SPEED"
                                : i == 4 ? "HEAVY ARMOR"
                                        : i == 3 ? "AGILITY / FAST DODGE"
                                                : i == 5 ? "STEALTH / RAPID FIRE"
                                                        : i == 6 ? "ADVANCED COMBAT" : "BALANCED COMBAT";
                DrawText(stat, 120, y + 23, 10, SKYBLUE);
                if (i == 0) {
                    DrawText("OWNED", 420, y + 14, 13, GREEN);
                } else if (ownsShip(i)) {
                    if (parseShip(user.equippedShip) == i) {
                        DrawText("EQUIPPED", 408, y + 14, 12, GREEN);
                    } else if (button("EQUIP", 420, y + 8, 105, 36)) {
                        user.equippedShip = String.valueOf(i);
                        db.saveUsers();
                        notice = SHIP_NAMES[i] + " EQUIPPED";
                        noticeKind = "good";
                    }
                } else if (level < SHIP_LEVELS[i]) {
                    DrawText("LOCKED  LV " + SHIP_LEVELS[i], 400, y + 14, 11, RED);
                } else if (user.coins < SHIP_COSTS[i]) {
                    DrawText("NEED " + SHIP_COSTS[i] + " GOLD", 390, y + 14, 11, GOLD);
                } else if (button("BUY " + SHIP_COSTS[i], 398, y + 8, 128, 36)) {
                    user.coins -= SHIP_COSTS[i];
                    user.ownedShips = user.ownedShips + "," + i;
                    user.equippedShip = String.valueOf(i);
                    db.saveUsers();
                    audio.play("power");
                    notice = SHIP_NAMES[i] + " PURCHASED AND EQUIPPED";
                    noticeKind = "good";
                }
            }
        }
        if (button("BACK TO MENU", 200, 855, 200, 35))
            screen = Screen.MENU;
    }

    private int pilotLevel() {
        return user == null ? 1 : Math.max(1, user.bosses + 1);
    }

    private void shopItem(String name, int level, int max, int x, int y, int type) {
        DrawText(name, x, y, 17, WHITE);
        DrawText("LEVEL " + level + " / " + max, x, y + 27, 13, SKYBLUE);
        int cost = 100 + (level * 125);
        DrawText(level >= max ? "MAX LEVEL" : "COST  " + cost + " COINS", x + 220, y + 10, 14, GOLD);
        if (button(level >= max ? "MAX" : "BUY", 400, y + 37, 95, 35)) {
            if (level < max && user.coins >= cost) {
                user.coins -= cost;
                if (type == 0)
                    user.damageLevel++;
                if (type == 1)
                    user.fireLevel++;
                if (type == 2)
                    user.shieldLevel++;
                db.saveUsers();
                audio.play("power");
            } else if (level < max) {
                notice = "NOT ENOUGH COINS";
                noticeKind = "bad";
            }
        }
    }

    private int parseShip(String s) {
        try {
            return Math.max(0, Math.min(6, Integer.parseInt(s)));
        } catch (Exception e) {
            return 0;
        }
    }

    private boolean ownsShip(int i) {
        return user != null && Arrays.asList(user.ownedShips.split(",")).contains(String.valueOf(i));
    }

    private void recordPickup(int type) {
        if (user == null)
            return;

        try {
            String[] a = user.inventory.split(",");
            int[] n = new int[6];

            for (int i = 0; i < Math.min(6, a.length); i++) {
                n[i] = Integer.parseInt(a[i]);
            }

            if (type >= 0 && type < 6) {
                n[type]++;
            }

            user.inventory = n[0] + "," + n[1] + "," + n[2]
                    + "," + n[3] + "," + n[4] + "," + n[5];

            db.saveUsers();

        } catch (Exception ex) {
            ErrorLogger.log("Inventory record", ex);
        }
    }

    private void claimDaily() {
        if (user == null) {
            notice = "LOGIN REQUIRED FOR DAILY REWARD";
            noticeKind = "bad";
            return;
        }
        String today = java.time.LocalDate.now().toString();
        if (today.equals(user.dailyClaim)) {
            notice = "DAILY REWARD ALREADY CLAIMED";
            noticeKind = "bad";
        } else {
            user.dailyClaim = today;
            user.coins += 75;
            db.saveUsers();
            notice = "DAILY REWARD: +75 COINS";
            noticeKind = "good";
            audio.play("power");
        }
    }

    private void drawInventory() {
        title("PILOT INVENTORY");
        panel(55, 300, 490, 480);

        if (user != null) {

            DrawText("POWER-UP STOCK  //  PICKUPS COLLECTED", 85, 340, 12, SKYBLUE);

            String[] labels = {
                    "HEALTH RESTORE",
                    "BULLET +2",
                    "BULLET +4",
                    "SHIELD",
                    "WINGMAN",
                    "RAPID FIRE"
            };

            String[] textureNames = {
                    "power_1",
                    "power_2",
                    "power_3",
                    "power_4",
                    "power_5",
                    "power_6"
            };

            String[] stock = user.inventory.split(",");

            int[] cardX = { 75, 230, 385, 75, 230, 385 };
            int[] cardY = { 375, 375, 375, 555, 555, 555 };

            for (int i = 0; i < 6; i++) {

                int cx = cardX[i];
                int cy = cardY[i];

                // Card background
                DrawRectangleRounded(
                        new Rectangle().x(cx).y(cy).width(145).height(155),
                        0.12f,
                        6,
                        new Color().r((byte) 8).g((byte) 25).b((byte) 55).a((byte) 150));

                // Fixed icon area
                Texture t = tex.get("power" + i);

                if (t != null) {
                    DrawTextureEx(
                            t,
                            new Vector2().x(cx + 36).y(cy + 12),
                            0,
                            0.12f,
                            WHITE);
                }

                // Name below icon
                DrawText(
                        labels[i],
                        cx + 8,
                        cy + 105,
                        10,
                        WHITE);

                // Collection count
                String count = i < stock.length ? stock[i] : "0";

                DrawText(
                        "OWNED: " + count,
                        cx + 8,
                        cy + 128,
                        11,
                        LIGHTGRAY);
            }

            DrawText(
                    "EQUIPPED SHIP: " + SHIP_NAMES[parseShip(user.equippedShip)],
                    90,
                    730,
                    13,
                    GOLD);
        }

        if (button("BACK TO MENU", 200, 790, 200, 45))
            screen = Screen.MENU;
    }

    private void drawMissions() {
        title("MISSIONS & ACHIEVEMENTS");
        panel(42, 225, 516, 540);
        if (user != null) {
            String[] m = {
                    "DESTROY 10 ENEMIES", "DEFEAT YOUR FIRST BOSS", "REACH SECTOR 5", "EARN 500 COINS",
                    "SCORE 5,000 POINTS"
            };
            int[] v = {
                    user.kills, user.bosses, user.highestStage, user.coins, user.best
            };
            int[] target = {
                    10, 1, 5, 500, 5000
            };
            for (int i = 0; i < m.length; i++) {
                int y = 292 + i * 82;
                DrawText(m[i], 90, y, 16, WHITE);
                DrawRectangle(90, y + 28, 360, 9, DARKGRAY);
                DrawRectangle(90, y + 28, (int) (360 * Math.min(1f, (float) v[i] / target[i])), 9, GREEN);
                DrawText(v[i] + " / " + target[i], 390, y + 42, 11, LIGHTGRAY);
            }
        }
        if (button("BACK TO MENU", 200, 790, 200, 38))
            screen = Screen.MENU;
    }

    private void drawDailyReward() {
        title("DAILY REWARD");
        panel(65, 330, 470, 390);
        DrawText("DAILY PILOT SUPPLY", 172, 365, 22, SKYBLUE);
        DrawText("LOGIN BONUS", 250, 420, 15, LIGHTGRAY);
        DrawText("+75", 235, 470, 58, GOLD);
        DrawText("COINS", 260, 540, 20, WHITE);

        if (user == null) {
            DrawText("LOGIN REQUIRED TO CLAIM YOUR REWARD", 105, 600, 14, RED);
            if (button("LOGIN", 155, 640, 290, 42)) {
                screen = Screen.LOGIN;
                usernameInput = "";
                passwordInput = "";
                notice = "";
                usernameFocus = true;
            }
        } else {
            String today = java.time.LocalDate.now().toString();
            boolean claimed = today.equals(user.dailyClaim);

            String balanceLabel = "CURRENT BALANCE: ";
            String balanceCoins = user.coins + " COINS";
            DrawText(balanceLabel, 165, 590, 18, LIGHTGRAY);
            DrawText(balanceCoins, 165 + MeasureText(balanceLabel, 18), 590, 18, GOLD);

            if (claimed) {
                DrawText("TODAY'S REWARD ALREADY CLAIMED", 150, 630, 16, GREEN);
                DrawText("Come back tomorrow for another reward.", 153, 665, 15, LIGHTGRAY);
            } else {
                DrawText("YOUR DAILY REWARD IS READY!", 180, 630, 16, GREEN);
                if (button("CLAIM +75 COINS", 155, 660, 290, 42))
                    claimDaily();
            }

        }
        if (button("BACK TO MENU", 200, 755, 200, 38)) {
            notice = "";
            screen = Screen.MENU;
        }
    }

    private void drawBossGallery() {
        title("BOSS ARCHIVE");
        panel(42, 250, 516, 450);
        String[] names = {
                "CRIMSON DESTROYER", "FROST REAPER", "VOID EMPEROR", "SOLAR TITAN", "GALAXY NEMESIS"
        };
        for (int i = 0; i < 5; i++) {
            int x = 112 + (i % 2) * 218, y = 292 + (i / 2) * 132;
            Texture t = tex.get("boss" + i);
            if (t != null) {
                float w = 135, h = t.height() * (w / t.width());
                DrawTexturePro(t, new Rectangle().x(0).y(0).width(t.width()).height(t.height()),
                        new Rectangle().x(x).y(y).width(w).height(Math.min(82, h)), new Vector2().x(0).y(0), 0, WHITE);
            }
            DrawText(names[i], x - 15, y + 88, 11, SKYBLUE);
        }
        if (button("BACK TO MENU", 200, 710, 200, 38))
            screen = Screen.MENU;
    }

    private int dist(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2, dy = y1 - y2;
        return (int) Math.sqrt(dx * dx + dy * dy);
    }

    private static final class Star {
        float x, y, size, speed;

        Star(float x, float y, float s, float v) {
            this.x = x;
            this.y = y;
            size = s;
            speed = v;
        }
    }

    private static final class Shot {
        float x, y, vx, vy;
        boolean player;
        int damage;

        Shot(float x, float y, float vy, boolean p, int d) {
            this(x, y, 0, vy, p, d);
        }

        Shot(float x, float y, float vx, float vy, boolean p, int d) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            player = p;
            damage = d;
        }
    }

    private static final class Enemy {
        float x, y, fireTimer = 0, phase;
        int type, hp, maxHp;

        Enemy(float x, float y, int t) {
            this.x = x;
            this.y = y;
            type = t;
            phase = (float) (Math.random() * 6.28);
            maxHp = hp = t == 2 ? 4 : t == 3 ? 5 : t == 4 ? 3 : t == 7 ? 7 : t == 6 ? 3 : 1;
        }

        int radius() {
            return type == 7 ? 31 : type == 2 ? 29 : type == 6 ? 25 : 23;
        }

        void update(float dt, int stage) {
            fireTimer += dt;
            float ramp = Math.min(stage, 14) * 7.5f;
            float speed = (type == 1 ? 245
                    : type == 2 ? 72
                            : type == 3 ? 105
                                    : type == 4 ? 175 : type == 5 ? 205 : type == 6 ? 145 : type == 7 ? 82 : 135)
                    + ramp;
            y += speed * dt;
            phase += dt * (2.1f + stage * 0.12f);
            if (type == 1)
                x += (float) Math.sin(y * 0.035 + phase) * (105 + ramp) * dt;
            else if (type == 2)
                x += (float) Math.cos(phase * 1.9f) * (125 + ramp) * dt;
            else if (type == 3)
                x += (float) Math.sin(y * 0.018 + phase) * (82 + ramp * 0.5f) * dt;
            else if (type == 4)
                x += (float) Math.sin(phase * 2.8f) * (150 + ramp) * dt;
            else if (type == 5)
                x += (float) Math.cos(phase * 1.7f) * (108 + ramp) * dt;
            else if (type == 6)
                x += (float) Math.sin(phase * 3.4f) * (165 + ramp) * dt;
            else if (type == 7)
                x += (float) Math.sin(phase * 0.8f) * (60 + ramp * 0.35f) * dt;
            x = Math.max(32, Math.min(568, x));
        }
    }

    private static final class Blast {
        float x, y, time = 0, life;

        Blast(float x, float y, float l) {
            this.x = x;
            this.y = y;
            life = l;
        }
    }

    private static final class Drop {
        float x, y;
        int type;

        Drop(float x, float y, int t) {
            this.x = x;
            this.y = y;
            type = t;
        }
    }
}
