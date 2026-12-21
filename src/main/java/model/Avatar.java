// Avatar: one character's look, saved in User.avatar as JSON. The format is the same as the
// Next.js version's, so looks copied from the old database keep working:
// {"skin":0,"hairColor":0,"eyeColor":0,"items":{"hair":"messy",...,"hat":null},"tint":{"outfit":0}}
//
// It never changes: every "with..." method returns a new Avatar. parse() accepts anything and
// always returns a valid look, so text from the browser is safe to pass in.
package model;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Avatar {

    private static final Map<String, String> DEFAULT_ITEMS =
            Map.of("hair", "messy", "eyes", "normal", "outfit", "uniform", "glasses", "round");

    private final int skin;
    private final int hairColor;
    private final int eyeColor;
    private final Map<String, String> items; // category -> item key, null = none
    private final Map<String, Integer> tint; // category -> chosen colour of that item

    private Avatar(int skin, int hairColor, int eyeColor, Map<String, String> items, Map<String, Integer> tint) {
        this.skin = skin;
        this.hairColor = hairColor;
        this.eyeColor = eyeColor;
        this.items = items;
        this.tint = tint;
    }

    public int getSkin() { return skin; }
    public int getHairColor() { return hairColor; }
    public int getEyeColor() { return eyeColor; }

    /** The item key worn in this category, or null. */
    public String item(String category) { return items.get(category); }

    public int tint(String category) { return tint.getOrDefault(category, 0); }

    /** Reads stored or submitted JSON. Anything missing or unknown becomes the default. */
    public static Avatar parse(String json) {
        return parse(json, null);
    }

    /** Like parse(json), but paid items for which {@code owns} is false are taken off. */
    public static Avatar parse(String json, Predicate<String> owns) {
        String text = json == null || json.length() > 2000 ? "" : json;
        Map<String, String> rawItems = new HashMap<>();
        Matcher m = Pattern.compile("\"(\\w+)\"\\s*:\\s*(?:\"([\\w-]*)\"|null)").matcher(object(text, "items"));
        while (m.find()) rawItems.put(m.group(1), m.group(2));

        Map<String, String> items = new HashMap<>();
        Map<String, Integer> tint = new HashMap<>();
        String tints = object(text, "tint");
        for (Wardrobe.Category c : Wardrobe.CATEGORIES) {
            String key = rawItems.get(c.getKey());
            Wardrobe.Item it = key == null ? null : Wardrobe.find(c.getKey() + "/" + key);
            boolean allowed = it != null && (it.getPrice() == 0 || owns == null || owns.test(it.getId()));
            boolean none = c.isOptional() && rawItems.containsKey(c.getKey()) && key == null;
            String worn = allowed ? key : none ? null : DEFAULT_ITEMS.get(c.getKey());
            items.put(c.getKey(), worn);
            Wardrobe.Item chosen = worn == null ? null : Wardrobe.find(c.getKey() + "/" + worn);
            if (chosen != null && !chosen.getColors().isEmpty()) {
                tint.put(c.getKey(), clamp(number(tints, c.getKey()), chosen.getColors().size()));
            }
        }
        return new Avatar(clamp(number(text, "skin"), Wardrobe.SKINS.size()),
                clamp(number(text, "hairColor"), Wardrobe.HAIR_COLORS.size()),
                clamp(number(text, "eyeColor"), Wardrobe.EYE_COLORS.size()), items, tint);
    }

    /** The text between the braces of "name":{...}, or "". */
    private static String object(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\\{([^{}]*)}").matcher(json);
        return m.find() ? m.group(1) : "";
    }

    private static int number(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*(\\d{1,3})(?!\\d)").matcher(json);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private static int clamp(int index, int size) {
        return index >= 0 && index < size ? index : 0;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder("{\"skin\":").append(skin)
                .append(",\"hairColor\":").append(hairColor).append(",\"eyeColor\":").append(eyeColor).append(",\"items\":{");
        String sep = "";
        for (Wardrobe.Category c : Wardrobe.CATEGORIES) {
            String key = items.get(c.getKey());
            sb.append(sep).append('"').append(c.getKey()).append("\":").append(key == null ? "null" : "\"" + key + "\"");
            sep = ",";
        }
        sb.append("},\"tint\":{");
        sep = "";
        for (Wardrobe.Category c : Wardrobe.CATEGORIES) {
            if (!tint.containsKey(c.getKey())) continue;
            sb.append(sep).append('"').append(c.getKey()).append("\":").append(tint.get(c.getKey()));
            sep = ",";
        }
        return sb.append("}}").toString();
    }

    public Avatar withSkin(int index) { return new Avatar(index, hairColor, eyeColor, items, tint); }
    public Avatar withHairColor(int index) { return new Avatar(skin, index, eyeColor, items, tint); }
    public Avatar withEyeColor(int index) { return new Avatar(skin, hairColor, index, items, tint); }

    /** Puts on an item (key null = none) in its first colour. */
    public Avatar withItem(String category, String key) {
        Map<String, String> next = new HashMap<>(items);
        next.put(category, key);
        Avatar changed = new Avatar(skin, hairColor, eyeColor, next, tint).withTint(category, 0);
        return parse(changed.toJson());
    }

    public Avatar withTint(String category, int index) {
        Map<String, Integer> next = new HashMap<>(tint);
        next.put(category, index);
        return new Avatar(skin, hairColor, eyeColor, items, next);
    }
}
