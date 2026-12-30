// Wardrobe: the character creator's catalogue: what can be worn, what it costs, its colours and
// draw order. Pixel art lives in design/sprites/hero/<category>/<key>.txt (exported to
// web.SpriteData by "python -P design/build-app-assets.py"). To add an item: draw it, run the
// script, then add a line to ITEMS below.
package model;

import static java.util.Map.entry;

import java.util.HashMap;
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

    /** A free body colour: the swatch on its button and the letters it paints in the pixel art. */
    public record Shade(String name, String main, Map<Character, String> palette) {}

    public static final List<Category> CATEGORIES = List.of(
            new Category("hair", "Hair", false, 30, 8, 44, 2),
            new Category("eyes", "Eyes", false, 10, 8, 44, 2),
            new Category("outfit", "Outfit", false, 20, 0, 100, 1),
            new Category("hat", "Hat", true, 50, 8, 44, 2),
            new Category("glasses", "Glasses", true, 40, 8, 44, 2),
            new Category("extra", "Extras", true, 25, 8, 56, 2));

    public static final List<Shade> SKINS = List.of(
            skin("Fair", "#f3d2c1", "#d8ab9f", "#a97a76", "#fdebe1", "#8f4d49", "#d39a90"),
            skin("Tan", "#eab38e", "#c98d6b", "#a56c50", "#f6cba9", "#8f4640", "#cd8570"),
            skin("Brown", "#b97a55", "#965c3e", "#6f412c", "#cf9169", "#6e352c", "#a3634c"),
            skin("Dark", "#6e4630", "#4f3020", "#361f14", "#875b41", "#3f1d18", "#8a4a3c"));
    public static final List<Shade> HAIR_COLORS = List.of(
            hair("Brown", "#46322d", "#302324", "#6a4c40", "#5f4338"), hair("Black", "#2a2429", "#1a161b", "#463d49", "#2a2429"),
            hair("Blonde", "#c9963f", "#9c7030", "#e8c46a", "#8a6428"), hair("Silver", "#9a97a3", "#75727f", "#c9c6cc", "#6a6773"),
            hair("Red", "#8a3a2a", "#632619", "#b4573f", "#5e2a1f"), hair("Blue", "#2f4a7a", "#213558", "#4f6fa8", "#263c63"),
            hair("Pink", "#cb7690", "#a4546f", "#e8a0b4", "#8f4a60"), hair("White", "#d8d4dc", "#b0acb8", "#f4f2f6", "#9a95a3"));
    public static final List<Shade> EYE_COLORS = List.of(
            eyes("Brown", "#907b6d"), eyes("Black", "#4a4650"), eyes("Blue", "#4f86c6"),
            eyes("Green", "#5a9a6a"), eyes("Amber", "#c08a35"), eyes("Red", "#b0454f"));

    // Shared letters (all of them: design/sprites/hero/README.md): W/w eye white, p pupil, n lashes,
    // F/f/x shoes and R their heel, C/c shirt collar and cuffs, T/t/v trousers
    public static final Map<Character, String> BASE = Map.ofEntries(entry('W', "#fbf7f4"), entry('w', "#cfd3e2"),
            entry('p', "#2a2324"), entry('n', "#2f2023"), entry('F', "#f3efee"), entry('f', "#cac1c9"),
            entry('x', "#8f8797"), entry('R', "#cf554c"), entry('C', "#f5f2f3"), entry('c', "#bdb8cc"),
            entry('T', "#262a40"), entry('t', "#1a1d2f"), entry('v', "#383e5a"));

    public static final List<Item> ITEMS = List.of(
            plain("hair", "short", "Neat", 0), plain("hair", "messy", "Messy", 0),
            plain("hair", "long", "Long", 300), plain("hair", "spiky", "Spiky", 400),

            plain("eyes", "normal", "Normal", 0), plain("eyes", "sharp", "Sharp", 0),
            plain("eyes", "happy", "Happy", 150),

            // outfits: letters U main, u light, g dark, k darkest, L trim, K/D sash, T/t/v trousers
            new Item("outfit", "uniform", "School uniform", 0, 0, Map.of(), List.of(
                    cloth("Navy", "#2a3866", "#3c5190", "#1f2a50", "#151c39", Map.of('L', "#8d9fcc")),
                    cloth("Black", "#2b2b34", "#44444f", "#1f1f26", "#141419", Map.of('L', "#b0b4c0", 'T', "#26262e", 't', "#1a1a20", 'v', "#3a3a44")),
                    cloth("Maroon", "#6a2633", "#8a3f4d", "#4e1a25", "#35111a", Map.of('L', "#e0b890")))),
            new Item("outfit", "hoodie", "Hoodie", 300, 0, Map.of('T', "#3a3e4c", 't', "#292c38", 'v', "#50566a"), List.of(
                    cloth("Gray", "#6f757f", "#959ca6", "#575c66", "#3f434b", Map.of()),
                    cloth("Red", "#a83a44", "#c9636b", "#84303a", "#5e222c", Map.of()),
                    cloth("Green", "#3f7353", "#5f9a74", "#315a42", "#22402f", Map.of()))),
            new Item("outfit", "track", "Tracksuit", 400, 0, Map.of('L', "#ececf2"), List.of(
                    tracksuit("Black", "#2b2b34", "#44444f", "#1f1f26", "#141419"),
                    tracksuit("Blue", "#2c4f8a", "#4369a8", "#214076", "#172e56"),
                    tracksuit("Red", "#a83a44", "#c9636b", "#84303a", "#5e222c"))),
            new Item("outfit", "deel", "Mongolian deel", 800, 0, Map.of('T', "#4a3a34", 't', "#352925", 'v', "#604c44"), List.of(
                    cloth("Blue", "#2c5494", "#4a78bd", "#214076", "#172e56", Map.of('L', "#e0b04c", 'K', "#d9822b", 'D', "#a85f1e")),
                    cloth("Red", "#8a2c35", "#b04a54", "#6b2029", "#4a151c", Map.of('L', "#f2cc6b", 'K', "#2c4f8a", 'D', "#1d355e")),
                    cloth("Green", "#2f6b55", "#4a8c72", "#245240", "#183a2d", Map.of('L', "#e0b04c", 'K', "#c9636b", 'D', "#9e3f47")))),

            // hats: letters a main, b light, c dark, d detail (the crown uses b as its dark shade)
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

            new Item("glasses", "round", "Glasses", 0, 0, Map.of('a', "#1f1d27", 'b', "#403c4a"), List.of()),
            new Item("glasses", "sun", "Sunglasses", 250, 0, Map.of('a', "#1a1a22", 'b', "#403c4a"), List.of()),

            new Item("extra", "scarf", "Scarf", 350, 0, Map.of(), List.of(
                    new Variant("Red", Map.of('a', "#c9636b", 'b', "#fcfbfe", 'c', "#9e3f47")),
                    new Variant("Blue", Map.of('a', "#2c4f8a", 'b', "#f2cc6b", 'c', "#1d355e")))),
            new Item("extra", "headphones", "Headphones", 500, 45, Map.of(), List.of(
                    new Variant("Black", Map.of('a', "#2b2b36", 'b', "#565668", 'c', "#c9636b")),
                    new Variant("White", Map.of('a', "#d5dbe0", 'b', "#fcfbfe", 'c', "#40514e")))));

    private static Item plain(String category, String key, String name, int price) {
        return new Item(category, key, name, price, 0, Map.of(), List.of());
    }

    private static Shade skin(String name, String main, String shade, String deep, String light, String mouth, String lips) {
        return new Shade(name, main, Map.of('S', main, 's', shade, 'd', deep, 'l', light, 'M', mouth, 'm', lips));
    }

    private static Shade hair(String name, String main, String dark, String light, String brows) {
        return new Shade(name, main, Map.of('H', main, 'h', dark, 'J', light, 'B', brows));
    }

    private static Shade eyes(String name, String main) {
        return new Shade(name, main, Map.of('P', main));
    }

    private static Variant cloth(String name, String main, String light, String dark, String darkest, Map<Character, String> more) {
        Map<Character, String> p = new HashMap<>(more);
        p.putAll(Map.of('U', main, 'u', light, 'g', dark, 'k', darkest));
        return new Variant(name, Map.copyOf(p));
    }

    /** Trousers in the same cloth as the jacket. */
    private static Variant tracksuit(String name, String main, String light, String dark, String darkest) {
        return cloth(name, main, light, dark, darkest, Map.of('T', dark, 't', darkest, 'v', main));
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
