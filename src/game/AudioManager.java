package game;

import static com.raylib.Raylib.*;
import java.nio.file.*;
import java.util.*;

final class AudioManager {
    private final Map<String, Sound> sounds = new HashMap<>();
    private boolean ready = false;
    private float volume = 0.75f, musicVolume = 0.45f;
    private Music music;

    void load(float v) {
        volume = v;
        try {
            InitAudioDevice();
            ready = IsAudioDeviceReady();
        } catch (Throwable t) {
            ready = false;
        }
        if (!ready)
            return;
        loadSound("shoot", "assets/sounds/shoot.wav");
        loadSound("explosion", "assets/sounds/explosion.wav");
        loadSound("boss", "assets/sounds/boss.wav");
        loadSound("power", "assets/sounds/power.wav");
        loadSound("click", "assets/sounds/click.wav");
        loadSound("hit", "assets/sounds/hit.wav");
        try {
            if (Files.exists(Paths.get("assets/sounds/space_ambience.mp3"))) {
                music = LoadMusicStream("assets/sounds/space_ambience.mp3");
                SetMusicVolume(music, musicVolume);
                PlayMusicStream(music);
            }
        } catch (Throwable ignored) {
        }
    }

    private void loadSound(String key, String path) {
        try {
            if (Files.exists(Paths.get(path)))
                sounds.put(key, LoadSound(path));
        } catch (Throwable ignored) {
        }
    }

    void update() {
        if (ready && music != null) {
            try {
                UpdateMusicStream(music);
            } catch (Throwable ignored) {
            }
        }
    }

    void setMusicVolume(float v) {
        musicVolume = DataStore.clamp(v, 0, 1);
        if (ready && music != null)
            try {
                SetMusicVolume(music, musicVolume);
            } catch (Throwable ignored) {
            }
    }

    void setVolume(float v) {
        volume = DataStore.clamp(v, 0, 1);
        for (Sound s : sounds.values())
            SetSoundVolume(s, volume);
    }

    void play(String key) {
        if (!ready)
            return;
        Sound s = sounds.get(key);
        if (s != null) {
            try {
                SetSoundVolume(s, volume);
                PlaySound(s);
            } catch (Throwable ignored) {
            }
        }
    }

    void close() {
        if (ready) {
            if (music != null)
                try {
                    StopMusicStream(music);
                    UnloadMusicStream(music);
                } catch (Throwable ignored) {
                }
            for (Sound s : sounds.values())
                try {
                    UnloadSound(s);
                } catch (Throwable ignored) {
                }
            try {
                CloseAudioDevice();
            } catch (Throwable ignored) {
            }
        }
        sounds.clear();
    }
}
