package twin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * twin/robot.properties: the things about the real robot that its code can't tell, like how heavy
 * it is and which way each motor is mounted. A value ending in {@code ?} is a guess that nobody
 * has measured yet; the page lists those, because that's where the twin and the robot may differ.
 */
public final class Settings {
    private final Map<String, String> values = new LinkedHashMap<>();
    private final List<Map<String, Object>> all = new ArrayList<>();

    Settings(Path file) throws IOException {
        String comment = "";
        boolean used = false;       // Lines right below each other share the comment above them
        for (String line : new String(Files.readAllBytes(file), StandardCharsets.UTF_8).split("\r?\n")) {
            line = line.trim();
            if (line.startsWith("#")) {
                comment = ((used ? "" : comment + " ") + line.substring(1).trim()).trim();
                used = false;
                continue;
            }
            int equals = line.indexOf('=');
            if (equals < 0) {
                comment = "";
                continue;
            }
            used = true;
            String key = line.substring(0, equals).trim();
            String value = line.substring(equals + 1).trim();
            boolean guess = value.endsWith("?");
            if (guess) value = value.substring(0, value.length() - 1).trim();
            Map<String, Object> setting = new LinkedHashMap<>();
            setting.put("name", key);
            setting.put("value", value);
            setting.put("guess", guess);
            setting.put("about", comment);
            all.add(setting);
            values.put(key, value);
        }
    }

    /** Every line of the file, for the page: name, value, guess (nobody has measured it yet) and about. */
    List<Map<String, Object>> all() {
        return all;
    }

    public boolean has(String key) {
        return values.containsKey(key);
    }

    public String text(String key, String otherwise) {
        return values.getOrDefault(key, otherwise);
    }

    public double number(String key, double otherwise) {
        String value = values.get(key);
        if (value == null) return otherwise;
        return parse(key, value);
    }

    /** One number inside a line like {@code motor.lift = rpm=312 ticks=537.7}. */
    double number(String key, String part, double otherwise) {
        for (String word : text(key, "").split("\\s+")) {
            if (word.startsWith(part + "=")) return parse(key, word.substring(part.length() + 1));
        }
        return otherwise;
    }

    /** One word inside a line like {@code motor.flywheel2 = shaft=flywheel reversed}. */
    String word(String key, String part, String otherwise) {
        for (String word : text(key, "").split("\\s+")) {
            if (word.startsWith(part + "=")) return word.substring(part.length() + 1);
        }
        return otherwise;
    }

    boolean says(String key, String word) {
        for (String each : text(key, "").split("\\s+")) if (each.equals(word)) return true;
        return false;
    }

    private static double parse(String key, String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("twin/robot.properties: " + key + " should be a number, not \"" + value + "\"");
        }
    }
}
