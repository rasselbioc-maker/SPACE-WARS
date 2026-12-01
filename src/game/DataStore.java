package game;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

//
// TXT database with salted PBKDF2 password hashes and atomic replacement saves part rani sa pag store sa mga data.
//
final class DataStore {
    static final class User {
        String name, passwordHash, recoveryHash = "";
        int coins, best, games, kills, bosses, highestStage, damageLevel, fireLevel, shieldLevel;
        String ownedShips = "0", equippedShip = "0", inventory = "0", dailyClaim = "", missionProgress = "0,0,0";

        User(String n, String h) {
            name = n;
            passwordHash = h;
            coins = 0;
            best = 0;
            games = 0;
            kills = 0;
            bosses = 0;
            highestStage = 1;
        }
    }

    private final Path dir = Paths.get("data");
    private final Path usersFile = dir.resolve("users.txt");
    private final Path scoresFile = dir.resolve("scores.txt");
    private final Path settingsFile = dir.resolve("settings.txt");
    private final Map<String, User> users = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    float musicVolume = 0.45f, sfxVolume = 0.75f;
    boolean screenShake = true;

    void load() {
        try {
            Files.createDirectories(dir);
        } catch (IOException ignored) {
        }
        users.clear();
        if (Files.exists(usersFile))
            try (BufferedReader br = Files.newBufferedReader(usersFile, StandardCharsets.UTF_8)) {
                String line;
                while ((line = br.readLine()) != null) {
                    try {
                        String[] p = line.split("\\|", -1);
                        if (p.length < 11)
                            continue;
                        User u = new User(dec(p[0]), p[1]);
                        u.coins = num(p[2]);
                        u.best = num(p[3]);
                        u.games = num(p[4]);
                        u.kills = num(p[5]);
                        u.bosses = num(p[6]);
                        u.highestStage = Math.max(1, num(p[7]));
                        u.damageLevel = num(p[8]);
                        u.fireLevel = num(p[9]);
                        u.shieldLevel = num(p[10]);
                        if (p.length > 11)
                            u.ownedShips = p[11];
                        if (p.length > 12)
                            u.equippedShip = p[12];
                        if (p.length > 13)
                           u.inventory = p[13];
                        if (p.length > 14)
                            u.dailyClaim = p[14];
                        if (p.length > 15)
                            u.missionProgress = p[15];
                        if (p.length > 16)
                            u.recoveryHash = p[16];
                        users.put(u.name, u);
                    } catch (Exception ignored) {
                    }
                }
            } catch (IOException ignored) {
            }
        if (Files.exists(settingsFile))
            try (BufferedReader br = Files.newBufferedReader(settingsFile)) {
                String line;
                while ((line = br.readLine()) != null) {
                    String[] p = line.split("=", 2);
                    if (p.length != 2)
                        continue;
                    if (p[0].equals("music"))
                        musicVolume = clamp(parseFloat(p[1], musicVolume), 0, 1);
                    if (p[0].equals("sfx"))
                        sfxVolume = clamp(parseFloat(p[1], sfxVolume), 0, 1);
                    if (p[0].equals("shake"))
                        screenShake = Boolean.parseBoolean(p[1]);
                }
            } catch (IOException ignored) {
            }
        validateDatabase();
        saveScores();
    }

    String registrationError(String name, String password, String confirm) {
        String n = name.trim();
        if (!n.matches("[A-Za-z0-9_]{3,16}"))
            return "USERNAME MUST BE 3-16 LETTERS or NUMBERS";
        if (users.containsKey(n))
            return "USERNAME ALREADY USED. TRY ANOTHER.";
        if (password.length() < 6)
            return "PASSWORD MUST HAVE AT LEAST 6 CHARACTERS.";
        if (!password.equals(confirm))
            return "PASSWORDS DO NOT MATCH.";
        return "";
    }

    boolean usernameAvailable(String name) {
        String n = name.trim();
        return n.matches("[A-Za-z0-9_]{3,16}") && !users.containsKey(n);
    }

    private void validateDatabase() {
        Set<String> seen = new HashSet<>();
        for (User u : users.values()) {
            if (u.name == null || !u.name.matches("[A-Za-z0-9_]{3,16}"))
                ErrorLogger.info("DATABASE VALIDATION: invalid username record");
            if (!seen.add(u.name.toLowerCase(Locale.ROOT)))
                ErrorLogger.info("DATABASE VALIDATION: duplicate username " + u.name);
            if (u.coins < 0 || u.best < 0 || u.kills < 0 || u.bosses < 0)
                ErrorLogger.info("DATABASE VALIDATION: negative statistic for " + u.name);
            u.coins = Math.max(0, u.coins);
            u.best = Math.max(0, u.best);
            u.kills = Math.max(0, u.kills);
            u.bosses = Math.max(0, u.bosses);
            u.highestStage = Math.max(1, u.highestStage);
        }
        ErrorLogger.info("DATABASE VALIDATION COMPLETE: " + users.size() + " pilot records loaded");
    }

    boolean register(String name, String password, String recoveryPin) {
        String n = name.trim();
        if (!n.matches("[A-Za-z0-9_]{3,16}") || password.length() < 6 || recoveryPin.trim().length() < 4
                || users.containsKey(n))
            return false;
        User created = new User(n, hash(password));
        created.recoveryHash = hash(recoveryPin);
        users.put(n, created);
        saveUsers();
        return true;
    }

    boolean resetPassword(String name, String pin, String newPassword, String confirm) {
        User u = users.get(name.trim());
        if (u == null || u.recoveryHash == null || u.recoveryHash.isEmpty() || !verify(pin, u.recoveryHash))
            return false;
        if (newPassword.length() < 6 || !newPassword.equals(confirm))
            return false;
        u.passwordHash = hash(newPassword);
        saveUsers();
        return true;
    }

    User login(String name, String password) {
        User u = users.get(name.trim());
        return u != null && verify(password, u.passwordHash) ? u : null;
    }

    void saveUsers() {
        try {
            Files.createDirectories(dir);
            Path tmp = usersFile.resolveSibling("users.tmp");
            try (BufferedWriter bw = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                for (User u : users.values())
                    bw.write(enc(u.name) + "|" + u.passwordHash + "|" + u.coins + "|" + u.best + "|" + u.games + "|"
                            + u.kills + "|" + u.bosses + "|" + u.highestStage + "|" + u.damageLevel + "|" + u.fireLevel
                            + "|" + u.shieldLevel + "|" + u.ownedShips + "|" + u.equippedShip + "|" + u.inventory + "|"
                            + u.dailyClaim + "|" + u.missionProgress + "|" + u.recoveryHash + "\n");
            }
            try {
                Files.move(tmp, usersFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ex) {
                Files.move(tmp, usersFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            System.err.println("Could not save users: " + ex.getMessage());
        }
    }

    void saveScores() {
        try {
            Files.createDirectories(dir);
            Path tmp = scoresFile.resolveSibling("scores.tmp");
            try (BufferedWriter bw = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                List<User> list = new ArrayList<>(users.values());
                list.sort((a, b) -> Integer.compare(b.best, a.best));
                for (User u : list)
                    bw.write(u.name + "|" + u.best + "|" + u.bosses + "|" + u.highestStage + "\n");
            }
            try {
                Files.move(tmp, scoresFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException ex) {
                Files.move(tmp, scoresFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            ErrorLogger.log("Save scores", ex);
        }
    }

    void saveSettings() {
        try {
            Files.createDirectories(dir);
            Path tmp = settingsFile.resolveSibling("settings.tmp");
            Files.write(tmp, Arrays.asList("music=" + musicVolume, "sfx=" + sfxVolume, "shake=" + screenShake),
                    StandardCharsets.UTF_8);
            try {
                Files.move(tmp, settingsFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                Files.move(tmp, settingsFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            System.err.println("Could not save settings: " + ex.getMessage());
        }
    }

    List<User> ranking() {
        List<User> l = new ArrayList<>(users.values());
        l.sort((a, b) -> Integer.compare(b.best, a.best));
        return l;
    }

    List<User> allUsers() {
        return new ArrayList<>(users.values());
    }

    boolean adjustCoins(String name, int amount) {
        User u = users.get(name);
        if (u == null)
            return false;
        u.coins = Math.max(0, u.coins + amount);
        saveUsers();
        saveScores();
        return true;
    }

    boolean resetProgress(String name) {
        User u = users.get(name);
        if (u == null)
            return false;
        u.coins = 0;
        u.best = 0;
        u.games = 0;
        u.kills = 0;
        u.bosses = 0;
        u.highestStage = 1;
        u.damageLevel = 0;
        u.fireLevel = 0;
        u.shieldLevel = 0;
        u.ownedShips = "0";
        u.equippedShip = "0";
        u.inventory = "0,0,0,0";
        u.dailyClaim = "";
        u.missionProgress = "0,0,0";
        saveUsers();
        saveScores();
        return true;
    }

    boolean adminResetPassword(String name, String password) {
        User u = users.get(name);
        if (u == null || password.length() < 6)
            return false;
        u.passwordHash = hash(password);
        saveUsers();
        return true;
    }

    boolean deleteUser(String name) {
        if (users.remove(name) == null)
            return false;
        saveUsers();
        saveScores();
        return true;
    }

    private static String hash(String password) {
        try {
            byte[] salt = new byte[16];
            new java.security.SecureRandom().nextBytes(salt);
            javax.crypto.SecretKeyFactory factory = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            javax.crypto.spec.PBEKeySpec spec = new javax.crypto.spec.PBEKeySpec(password.toCharArray(), salt, 120000,
                    256);
            byte[] derived = factory.generateSecret(spec).getEncoded();
            spec.clearPassword();
            return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(derived);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean verify(String password, String stored) {
        try {
            String[] p = stored.split(":", 2);
            if (p.length != 2)
                return false;
            byte[] salt = Base64.getDecoder().decode(p[0]);
            byte[] expected = Base64.getDecoder().decode(p[1]);
            javax.crypto.SecretKeyFactory factory = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            javax.crypto.spec.PBEKeySpec spec = new javax.crypto.spec.PBEKeySpec(password.toCharArray(), salt, 120000,
                    256);
            byte[] actual = factory.generateSecret(spec).getEncoded();
            spec.clearPassword();
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    private static String enc(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String dec(String s) {
        return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return 0;
        }
    }

    private static float parseFloat(String s, float d) {
        try {
            return Float.parseFloat(s);
        } catch (Exception e) {
            return d;
        }
    }

    static float clamp(float v, float a, float b) {
        return Math.max(a, Math.min(b, v));
    }
}
