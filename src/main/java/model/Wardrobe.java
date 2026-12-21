// Wardrobe: the character creator's catalogue: what can be worn, what it costs, its colours and
// draw order. Pixel art lives in design/sprites/avatar/<category>/<key>.txt (exported to
// web.SpriteData by "python -P design/build-app-assets.py"). To add an item: draw it, run the
// script, then add a line to ITEMS below.
package model;

import java.util.List;
import java.util.Map;

public final class Wardrobe {

    private Wardrobe() {}

    /** One tab of the shop. crop* and scale say how much of the character its option cards show. */
    public static final class Category {
        private final String key;
        private final String label;
        private final boolean optional; // may be "None"
        private final int z;            // draw order, higher = on top
        private final int cropTop;
        private final int cropRows;
        private final int scale;

        Category(String key, String label, boolean optional, int z, int cropTop, int cropRows, int scale) {
            this.key = key;
            this.label = label;
            this.optional = optional;
            this.z = z;
            this.cropTop = cropTop;
            this.cropRows = cropRows;
            this.scale = scale;
        }

        public String getKey() { return key; }
        public String getLabel() { return label; }
        public boolean isOptional() { return optional; }
        public int getZ() { return z; }
        public int getCropTop() { return cropTop; }
        public int getCropRows() { return cropRows; }
        public int getScale() { return scale; }
    }

    /** A named colour choice: the letters it paints in the pixel art. */
    public static final class Variant {
        private final String name;
        private final Map<Character, String> palette;

        Variant(String name, Map<Character, String> palette) {
            this.name = name;
            this.palette = palette;
        }

        public String getName() { return name; }
        public Map<Character, String> getPalette() { return palette; }

        /** The colour shown on the swatch button. */
        public String getHex() { return palette.getOrDefault('U', palette.get('a')); }
    }

    public static final class Item {
        private final String category;
        private final String key;
        private final String name;
        private final int price; // coins; 0 = free for everyone
        private final int z;     // 0 = use the category's draw order
        private final Map<Character, String> palette;
        private final List<Variant> colors;

        Item(String category, String key, String name, int price, int z, Map<Character, String> palette, List<Variant> colors) {
            this.category = category;
            this.key = key;
            this.name = name;
            this.price = price;
            this.z = z;
            this.palette = palette;
            this.colors = colors;
        }

        public String getId() { return category + "/" + key; }
        public String getCategory() { return category; }
        public String getKey() { return key; }
        public String getName() { return name; }
        public int getPrice() { return price; }
        public int getZ() { return z; }
        public Map<Character, String> getPalette() { return palette; }
        public List<Variant> getColors() { return colors; }
    }

    /** A free body colour: main shade and second shade. */
    public record Shade(String name, String main, String second) {}

    public static final List<Category> CATEGORIES = List.of(
            new Category("hair", "Hair", false, 30, 4, 44, 2),
            new Category("eyes", "Eyes", false, 10, 4, 44, 2),
            new Category("outfit", "Outfit", false, 20, 0, 100, 1),
            new Category("hat", "Hat", true, 50, 4, 44, 2),
            new Category("glasses", "Glasses", true, 40, 4, 44, 2),
            new Category("extra", "Extras", true, 25, 4, 56, 2));

    public static final List<Shade> SKINS = List.of(
            new Shade("Fair", "#f8dcca", "#deb2a0"), new Shade("Tan", "#eab38e", "#c98d6b"),
            new Shade("Brown", "#b97a55", "#8a5638"), new Shade("Dark", "#6e4630", "#4a2e20"));
    public static final List<Shade> HAIR_COLORS = List.of(
            new Shade("Brown", "#422e22", "#6e503a"), new Shade("Black", "#1f1a1e", "#3d3640"),
            new Shade("Blonde", "#c9963f", "#e8c46a"), new Shade("Silver", "#9a97a3", "#c9c6cc"),
            new Shade("Red", "#8a3a2a", "#b4573f"), new Shade("Blue", "#2f4a7a", "#4f6fa8"),
            new Shade("Pink", "#c9748e", "#e8a0b4"), new Shade("White", "#d8d4dc", "#f4f2f6"));
    public static final List<Shade> EYE_COLORS = List.of(
            new Shade("Brown", "#3a281e", ""), new Shade("Black", "#1a1a22", ""), new Shade("Blue", "#2f5f9a", ""),
            new Shade("Green", "#3f7a4f", ""), new Shade("Amber", "#9a6a1f", ""), new Shade("Red", "#8a2f3a", ""));

    // Shared letters: O outline, S/s skin, H/J hair, P iris, W white, R blush, M mouth, F/f shoes
    public static final Map<Character, String> BASE = Map.of('O', "#16121c", 'W', "#ececf2", 'R', "#f0b6ac",
            'M', "#783a3a", 'F', "#0e0c10", 'f', "#3c3840");

    public static final List<Item> ITEMS = List.of(
            plain("hair", "short", "Neat", 0), plain("hair", "messy", "Messy", 0),
            plain("hair", "long", "Long", 300), plain("hair", "spiky", "Spiky", 400),

            plain("eyes", "normal", "Normal", 0), plain("eyes", "sharp", "Sharp", 0),
            plain("eyes", "happy", "Happy", 150),

            new Item("outfit", "uniform", "School uniform", 0, 0, Map.of('q', "#bec0cc", 'L', "#d6ac48"), List.of(
                    cloth("Navy", "#222642", "#3a4066", "#16182c"), cloth("Black", "#1e1e24", "#34343e", "#121216"),
                    cloth("Maroon", "#5a1f2a", "#7a3340", "#3a121a"))),
            new Item("outfit", "hoodie", "Hoodie", 300, 0, Map.of('q', "#3a3e44"), List.of(
                    cloth("Gray", "#6b7078", "#8a9098", "#4a4e55"), cloth("Red", "#a83a44", "#c9636b", "#7a2830"),
                    cloth("Green", "#3f6b4f", "#568a68", "#2a4a36"))),
            new Item("outfit", "track", "Tracksuit", 400, 0, Map.of(), List.of(
                    cloth("Black", "#1e1e24", "#34343e", "#121216"), cloth("Blue", "#2c4f8a", "#4369a8", "#1d355e"),
                    cloth("Red", "#a83a44", "#c9636b", "#7a2830"))),
            new Item("outfit", "deel", "Mongolian deel", 800, 0, Map.of(), List.of(
                    deel("Blue", "#2c4f8a", "#4369a8", "#1d355e", "#d6ac48", "#d9822b"),
                    deel("Red", "#8a2c35", "#a8434d", "#5e1d24", "#f2cc6b", "#2c4f8a"),
                    deel("Green", "#2f6b55", "#45876d", "#1f4a3a", "#d6ac48", "#c9636b"))),

            // hats: letters a main, b light, c dark, d detail
            new Item("hat", "cap", "Cap", 250, 0, Map.of(), List.of(
                    hat("Red", "#c9636b", "#e08890", "#9e3f47", "#fcfbfe"),
                    hat("Navy", "#2c3a6a", "#4a5a8f", "#1a2244", "#f2cc6b"),
                    hat("Black", "#26262e", "#44444f", "#121216", "#fcfbfe"))),
            new Item("hat", "beanie", "Beanie", 300, 0, Map.of(), List.of(
                    hat("Pink", "#c9636b", "#e08890", "#9e3f47", "#fcfbfe"),
                    hat("Green", "#4f8a68", "#6fa886", "#2a4a36", "#f2cc6b"),
                    hat("Yellow", "#f2cc6b", "#f7dc96", "#c98d6b", "#fcfbfe"))),
            new Item("hat", "crown", "Crown", 2000, 0,
                    Map.of('a', "#f2cc6b", 'b', "#c98d6b", 'c', "#c9636b", 'd', "#fcfbfe"), List.of()),

            new Item("glasses", "round", "Glasses", 0, 0, Map.of('b', "#688496"), List.of()),
            new Item("glasses", "sun", "Sunglasses", 250, 0, Map.of('a', "#1a1a22", 'b', "#5a6a8a"), List.of()),

            new Item("extra", "scarf", "Scarf", 350, 0, Map.of(), List.of(
                    new Variant("Red", Map.of('a', "#c9636b", 'b', "#fcfbfe", 'c', "#c9636b")),
                    new Variant("Blue", Map.of('a', "#2c4f8a", 'b', "#f2cc6b", 'c', "#2c4f8a")))),
            new Item("extra", "headphones", "Headphones", 500, 45, Map.of(), List.of(
                    new Variant("Black", Map.of('a', "#2a2a33", 'c', "#c9636b")),
                    new Variant("White", Map.of('a', "#e5e9ec", 'c', "#40514e")))));

    private static Item plain(String category, String key, String name, int price) {
        return new Item(category, key, name, price, 0, Map.of(), List.of());
    }

    private static Variant cloth(String name, String main, String light, String dark) {
        return new Variant(name, Map.of('U', main, 'u', light, 'g', dark));
    }

    private static Variant deel(String name, String main, String light, String dark, String trim, String sash) {
        return new Variant(name, Map.of('U', main, 'u', light, 'g', dark, 'L', trim, 'K', sash));
    }

    private static Variant hat(String name, String main, String light, String dark, String detail) {
        return new Variant(name, Map.of('a', main, 'b', light, 'c', dark, 'd', detail));
    }

    /** The item with this id ("hat/cap"), or null. */
    public static Item find(String id) {
        for (Item it : ITEMS) {
            if (it.getId().equals(id)) return it;
        }
        return null;
    }

    public static List<Item> itemsOf(String category) {
        return ITEMS.stream().filter(it -> it.getCategory().equals(category)).toList();
    }

    /** The category with this key, or null. */
    public static Category category(String key) {
        for (Category c : CATEGORIES) {
            if (c.getKey().equals(key)) return c;
        }
        return null;
    }
}
