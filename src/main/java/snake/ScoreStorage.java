package snake;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Arrays;

public final class ScoreStorage {
    public enum Difficulty {
        EASY, MEDIUM, HARD;

        String label() {
            return switch (this) {
                case EASY -> "Easy";
                case MEDIUM -> "Medium";
                case HARD -> "Hard";
            };
        }
    }

    private static final String APP_SECRET = "SnakeGame-HighScores-v1";
    private static final Path STORE_PATH = Path.of(System.getProperty("user.home"), ".snake-game", "scores.dat");
    private static final int GCM_TAG_LENGTH = 128;
    private static final int GCM_IV_LENGTH = 12;
    private static final int KEY_LENGTH = 256;
    private static final int PBKDF2_ITERATIONS = 65536;

    private final int[] highScores = new int[Difficulty.values().length];

    public ScoreStorage() {
        load();
    }

    public int getHighScore(Difficulty difficulty) {
        return highScores[difficulty.ordinal()];
    }

    public int recordScore(Difficulty difficulty, int score) {
        int index = difficulty.ordinal();
        if (score > highScores[index]) {
            highScores[index] = score;
            save();
        }
        return highScores[index];
    }

    public void clearAll() {
        Arrays.fill(highScores, 0);
        save();
    }

    private void load() {
        Arrays.fill(highScores, 0);
        if (!Files.isRegularFile(STORE_PATH)) {
            return;
        }
        try {
            byte[] fileBytes = Files.readAllBytes(STORE_PATH);
            if (fileBytes.length <= GCM_IV_LENGTH) {
                return;
            }
            byte[] iv = Arrays.copyOfRange(fileBytes, 0, GCM_IV_LENGTH);
            byte[] cipherBytes = Arrays.copyOfRange(fileBytes, GCM_IV_LENGTH, fileBytes.length);
            byte[] plainBytes = decrypt(cipherBytes, iv);
            parsePayload(new String(plainBytes, StandardCharsets.UTF_8));
        } catch (Exception e) {
            System.err.println("Unable to load high scores: " + e.getMessage());
        }
    }

    private void save() {
        try {
            Files.createDirectories(STORE_PATH.getParent());
            String payload = serializePayload();
            byte[] iv = new byte[GCM_IV_LENGTH];
            new SecureRandom().nextBytes(iv);
            byte[] cipherBytes = encrypt(payload.getBytes(StandardCharsets.UTF_8), iv);
            byte[] fileBytes = new byte[GCM_IV_LENGTH + cipherBytes.length];
            System.arraycopy(iv, 0, fileBytes, 0, GCM_IV_LENGTH);
            System.arraycopy(cipherBytes, 0, fileBytes, GCM_IV_LENGTH, cipherBytes.length);
            Files.write(STORE_PATH, fileBytes);
        } catch (Exception e) {
            System.err.println("Unable to save high scores: " + e.getMessage());
        }
    }

    private String serializePayload() {
        return "E=" + highScores[Difficulty.EASY.ordinal()]
                + ";M=" + highScores[Difficulty.MEDIUM.ordinal()]
                + ";H=" + highScores[Difficulty.HARD.ordinal()]
                + ";V=1";
    }

    private void parsePayload(String payload) {
        for (String part : payload.split(";")) {
            String[] pair = part.split("=", 2);
            if (pair.length != 2) {
                continue;
            }
            int value;
            try {
                value = Integer.parseInt(pair[1].trim());
            } catch (NumberFormatException e) {
                continue;
            }
            if (value < 0) {
                continue;
            }
            switch (pair[0].trim()) {
                case "E" -> highScores[Difficulty.EASY.ordinal()] = value;
                case "M" -> highScores[Difficulty.MEDIUM.ordinal()] = value;
                case "H" -> highScores[Difficulty.HARD.ordinal()] = value;
                default -> { }
            }
        }
    }

    private SecretKey deriveKey() throws Exception {
        String machineBinding = System.getProperty("user.home", "")
                + "|" + System.getProperty("os.name", "")
                + "|" + System.getProperty("user.name", "");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] salt = digest.digest((APP_SECRET + machineBinding).getBytes(StandardCharsets.UTF_8));

        KeySpec spec = new PBEKeySpec(APP_SECRET.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH);
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        return new SecretKeySpec(factory.generateSecret(spec).getEncoded(), "AES");
    }

    private byte[] encrypt(byte[] plainBytes, byte[] iv) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(), new GCMParameterSpec(GCM_TAG_LENGTH, iv));
        return cipher.doFinal(plainBytes);
    }

    private byte[] decrypt(byte[] cipherBytes, byte[] iv) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(), new GCMParameterSpec(GCM_TAG_LENGTH, iv));
        return cipher.doFinal(cipherBytes);
    }
}
