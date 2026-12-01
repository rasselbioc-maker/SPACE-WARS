package game;

import static com.raylib.Raylib.*;
import static com.raylib.Colors.*;
import com.raylib.Raylib.*;

public class Main {
    private static final int VIRTUAL_WIDTH = 600;
    private static final int VIRTUAL_HEIGHT = 900;

    public static void main(String[] args) {
        InitWindow(VIRTUAL_WIDTH, VIRTUAL_HEIGHT, "SPACE WARS: ULTIMATE EDITION");
        SetTargetFPS(50);
        SetExitKey(0);

        RenderTexture virtualCanvas = LoadRenderTexture(VIRTUAL_WIDTH, VIRTUAL_HEIGHT);
        // Smooth the scaled fullscreen canvas to reduce visual aliasing.
        SetTextureFilter(virtualCanvas.texture(), TEXTURE_FILTER_BILINEAR);
        GameApp app = new GameApp();
        try {
            app.load();
            while (!WindowShouldClose() && !app.shouldExit()) {
                float dt = Math.min(GetFrameTime(), 0.033f);
                app.update(dt);

                BeginTextureMode(virtualCanvas);
                app.draw();
                EndTextureMode();

                float scale = Math.min((float) GetScreenWidth() / VIRTUAL_WIDTH,
                        (float) GetScreenHeight() / VIRTUAL_HEIGHT);
                float drawWidth = VIRTUAL_WIDTH * scale;
                float drawHeight = VIRTUAL_HEIGHT * scale;
                float offsetX = (GetScreenWidth() - drawWidth) * 0.5f;
                float offsetY = (GetScreenHeight() - drawHeight) * 0.5f;

                BeginDrawing();
                ClearBackground(BLACK);
                DrawTexturePro(virtualCanvas.texture(),
                        new Rectangle().x(0).y(0).width(VIRTUAL_WIDTH).height(-VIRTUAL_HEIGHT),
                        new Rectangle().x(offsetX).y(offsetY).width(drawWidth).height(drawHeight),
                        new Vector2().x(0).y(0), 0, WHITE);
                EndDrawing();
            }
        } catch (Throwable error) {
            ErrorLogger.log("Fatal game runtime", error);
            throw error;
        } finally {
            app.close();
            UnloadRenderTexture(virtualCanvas);
            CloseWindow();
        }
    }
}