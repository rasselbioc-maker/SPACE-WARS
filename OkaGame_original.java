import static com.raylib.Raylib.*;
import static com.raylib.Colors.*;
import java.util.ArrayList;
import com.raylib.Raylib.Vector2;
import com.raylib.Raylib.Texture;
import com.raylib.Raylib.Rectangle;

class Main {

    static class Enemy {
        int x, y; int size = 70; int speed = 3;
        Enemy(int x, int y) { this.x = x; this.y = y; }
        void update() { y += speed; }
    }
    static class Bullet {
        float x, y; float speed = 10f; boolean isBoss = false;
        Bullet(float x, float y) { this.x = x; this.y = y; }
        void update() { 
            if (isBoss) y += speed;
            else y -= speed;
        }
    }
    static class Explosion {
        float x, y; float timer = 0; float maxTime = 0.5f;
        Explosion(float x, float y) { this.x = x; this.y = y; }
    }

    public static void main(String[] args) {
        InitWindow(600, 900, "SPACE GAME");
        SetTargetFPS(60);

        // LOAD TANAN IMAGE/
        Texture bgTex = LoadTexture("assets/background.png");
        Texture playerTex = LoadTexture("assets/player.png");
        Texture enemyTex = LoadTexture("assets/enemy.png");
        Texture bossTex = LoadTexture("assets/boss.png");
        Texture bulletTex = LoadTexture("assets/bullet.png");
        Texture explosionTex = LoadTexture("assets/explosion.png");

        int playerX = 300, playerY = 750;
        int playerHP = 100, score = 0, highestScore = 0, level = 1, enemiesKilled = 0;

        ArrayList<Enemy> enemies = new ArrayList<>();
        ArrayList<Bullet> bullets = new ArrayList<>();
        ArrayList<Bullet> bossBullets = new ArrayList<>();
        ArrayList<Explosion> explosions = new ArrayList<>();

        boolean bossActive = false;
        int bossX = 240, bossY = 60, bossHP = 1000, bossMaxHP = 3000, bossDir = 1;
        float bossShootTimer = 0;

        boolean Startgame = false;
        boolean gameOver = false;
        float spawnTimer = 0, autoShootTimer = 0, nextBattleTimer = 0;
        boolean showNextBattle = false;

        while (!WindowShouldClose()) {
            if(!Startgame){
                if(IsKeyDown(KEY_ENTER)) {
                    Startgame = true;
                    
                }
            }else if(Startgame = true) {
                Startgame = true;
            
            if (!gameOver) {
                // WASD MOVE - FULL
                if (IsKeyDown(KEY_A) || IsKeyDown(KEY_LEFT)) if (playerX > 50) playerX -= 6;
                if (IsKeyDown(KEY_D) || IsKeyDown(KEY_RIGHT)) if (playerX < 550) playerX += 6;
                if (IsKeyDown(KEY_W) || IsKeyDown(KEY_UP)) if (playerY > 100) playerY -= 6;
                if (IsKeyDown(KEY_S) || IsKeyDown(KEY_DOWN)) if (playerY < 850) playerY += 6;

                // AUTO TIRA
                autoShootTimer += GetFrameTime();
                if (autoShootTimer > 0.20f) {
                    bullets.add(new Bullet(playerX, playerY - 55));
                    autoShootTimer = 0;
                }

                for (int i = bullets.size() - 1; i >= 0; i--) {
                    bullets.get(i).update();
                    if (bullets.get(i).y < -30) bullets.remove(i);
                }
                for (int i = bossBullets.size() - 1; i >= 0; i--) {
                    bossBullets.get(i).update();
                    if (bossBullets.get(i).y > 930) bossBullets.remove(i);
                }
                for (Enemy e : enemies) e.update();

                // COLLISION GAMIT VECTOR2 
                for (int i = bullets.size() - 1; i >= 0; i--) {
                    Bullet b = bullets.get(i);
                    boolean hit = false;
                    for (int j = enemies.size() - 1; j >= 0; j--) {
                        Enemy e = enemies.get(j);
                        if (CheckCollisionCircles(new Vector2().x(b.x).y(b.y), 12, new Vector2().x(e.x + 35).y(e.y + 35), 32)) {
                            explosions.add(new Explosion(e.x, e.y));
                            bullets.remove(i); enemies.remove(j);
                            score += 100; enemiesKilled++;
                            if (score > highestScore) highestScore = score;
                            hit = true; break;
                        }
                    }
                    if (hit) continue;
                    if (bossActive) {
                        if (CheckCollisionCircles(new Vector2().x(b.x).y(b.y), 12, new Vector2().x(bossX + 65).y(bossY + 65), 65)) {
                            bossHP -= 25; bullets.remove(i);
                            if (bossHP <= 0) {
                                explosions.add(new Explosion(bossX, bossY));
                                score += 3000; bossActive = false;
                                showNextBattle = true; nextBattleTimer = 0;
                                level++; enemiesKilled = 0;
                            }
                            break;
                        }
                    }
                }
            }
            

                if (bossActive) {
                    bossX += bossDir * (2 + level);
                    if (bossX < 10 || bossX > 470) bossDir *= -1;
                    bossShootTimer += GetFrameTime();
                    if (bossShootTimer > 0.6f) {
                        Bullet bb = new Bullet(bossX + 65, bossY + 100);
                        bb.isBoss = true; bb.speed = 5 + level;
                        bossBullets.add(bb);
                        bossShootTimer = 0;
                    }
                }

                for (int i = enemies.size() - 1; i >= 0; i--) {
                    Enemy e = enemies.get(i);
                    if (e.y > 900) { enemies.remove(i); continue; }
                    if (CheckCollisionCircles(new Vector2().x(playerX).y(playerY), 30, new Vector2().x(e.x + 35).y(e.y + 35), 32)) {
                        playerHP -= 20; explosions.add(new Explosion(e.x, e.y)); enemies.remove(i);
                    }
                }
                for (int i = bossBullets.size() - 1; i >= 0; i--) {
                    Bullet b = bossBullets.get(i);
                    if (CheckCollisionCircles(new Vector2().x(b.x).y(b.y), 12, new Vector2().x(playerX).y(playerY), 30)) {
                        playerHP -= 10; explosions.add(new Explosion(playerX, playerY)); bossBullets.remove(i);
                    }
                }

                if (enemiesKilled >= 10 && !bossActive && !showNextBattle) {
                    bossActive = true;
                    bossMaxHP = (int)(500 * Math.pow(1.3, level-1));
                    bossHP = bossMaxHP; bossX = 240; bossY = 60;
                    enemies.clear();
                }

                spawnTimer += GetFrameTime();
                float rate = Math.max(0.3f, 1.1f - level * 0.12f);
                if (spawnTimer > rate && !bossActive && !showNextBattle) {
                    enemies.add(new Enemy(GetRandomValue(20, 510), -80)); spawnTimer = 0;
                }

                for (int i = explosions.size() - 1; i >= 0; i--) {
                    explosions.get(i).timer += GetFrameTime();
                    if (explosions.get(i).timer > explosions.get(i).maxTime) explosions.remove(i);
                }

                if (showNextBattle) {
                    nextBattleTimer += GetFrameTime();
                    if (nextBattleTimer > 2.5f) showNextBattle = false;
                }

                if (playerHP <= 0) gameOver = true;

            
                if (IsKeyPressed(KEY_R)) {
                    Startgame = true;
                    enemies.clear(); bullets.clear(); bossBullets.clear(); explosions.clear();
                    playerX = 300; playerY = 750; playerHP = 100; score = 0;
                    level = 1; enemiesKilled = 0; bossActive = false; gameOver = false; bossHP = 500;
                }    
            
            }
            

            // ================= DRAWING  =================
            BeginDrawing();
            ClearBackground(BLACK);

            // BACKGROUND FULL SCREEN
            if (bgTex.width() > 0) {
                DrawTexturePro(bgTex, 
                    new Rectangle().x(0).y(0).width(bgTex.width()).height(bgTex.height()),
                    new Rectangle().x(0).y(0).width(600).height(900),
                    new Vector2().x(0).y(0), 0, WHITE);
                
            }
            
            if(!Startgame){
                DrawText("PRESS ENTER TO START THE GAME", 90, 400, 25, GOLD); 
                if(IsKeyDown(KEY_ENTER)) {
                    Startgame = false;
                }
            }
            else if(Startgame) {

            if (!gameOver) {
                // PLAYER 
                if (playerTex.width() > 0) DrawTextureEx(playerTex, new Vector2().x(playerX - 35).y(playerY - 35), 0, 0.30f, WHITE);
                else DrawCircle(playerX, playerY, 30, BLUE);

                for (Enemy e : enemies) {
                    if (enemyTex.width() > 0) DrawTextureEx(enemyTex, new Vector2().x(e.x - 5).y(e.y - 5), 0, 0.28f, WHITE);
                    else DrawRectangle(e.x, e.y, 70, 70, RED);
                }

                if (bossActive) {
                    if (bossTex.width() > 0) DrawTextureEx(bossTex, new Vector2().x(bossX - 30).y(bossY - 30), 0, 0.105f, WHITE);
                    else DrawRectangle(bossX, bossY, 130, 130, MAROON);
                    DrawRectangle(bossX, bossY - 18, 130, 12, DARKGRAY);
                    DrawRectangle(bossX, bossY - 18, (int)(130 * ((float)bossHP/bossMaxHP)), 12, RED);
                    DrawText("BOSS HP", bossX+25, bossY-38, 16, RED);
                }

                for (Bullet b : bullets) {
                    if (bulletTex.width() > 0) DrawTextureEx(bulletTex, new Vector2().x(b.x - 6).y(b.y - 10), 0, 0.25f, WHITE);
                    else DrawCircle((int)b.x, (int)b.y, 8, SKYBLUE);
                }
                for (Bullet b : bossBullets) {
                    DrawCircle((int)b.x, (int)b.y, 10, PINK);
                }

                for (Explosion ex : explosions) {
                    if (explosionTex.width() > 0) {
                        float s = 0.5f + (ex.timer / ex.maxTime) * 1.2f;
                        DrawTextureEx(explosionTex, new Vector2().x(ex.x - 30).y(ex.y - 30), 0, s, WHITE);
                    } else {
                        DrawCircle((int)ex.x, (int)ex.y, (int)(25 + ex.timer*90), ORANGE);
                    }
                }

                DrawText("HP: " + playerHP, 20, 15, 28, GREEN);
                DrawText("Score: " + score + " Lv:" + level, 20, 48, 24, YELLOW);
                DrawText("Best: " + highestScore, 20, 75, 20, GOLD);
                



                DrawText("Best: " + highestScore, 20, 75, 20, GOLD);

                if (showNextBattle) {
                    DrawRectangle(0, 380, 600, 80, new com.raylib.Raylib.Color().r((byte)0).g((byte)0).b((byte)0).a((byte)180));
                    DrawText("Welcome to the next battle!", 90, 395, 30, SKYBLUE);
                    DrawText("Level " + level + " - Faster Enemies! Stronger Boss!", 90, 430, 18, WHITE);
                }
            }
            
              
            else{
                String ach;
                if (score >= 5000) ach = "You are PRO PLAYER";
                else if (score >= 3000) ach = "You are ELITE PILOT";
                else if (score >= 1000) ach = "You are SKILLED FLYER";
                else ach = "Keep Training, Rookie";

                DrawText("GAME OVER!", 150, 300, 50, RED);
                DrawText("Score: " + score, 220, 380 , 30, WHITE);
                DrawText("Highest: " + highestScore, 165, 420, 30, GOLD);
                DrawText(ach, 160, 465, 26, YELLOW);
                DrawText("Press [R] to Restart", 155, 530, 28, SKYBLUE);
            }
            }
            

            EndDrawing();
        }

        UnloadTexture(bgTex); UnloadTexture(playerTex); UnloadTexture(enemyTex);
        UnloadTexture(bossTex); UnloadTexture(bulletTex); UnloadTexture(explosionTex);
        CloseWindow();
    }
}