// HeroSprite: draws the player's character from the layers in SpriteData as one inline <svg>.
//
// The worn layers are first painted onto a small grid of colours (Frame), so hidden pixels are never
// sent to the browser. Each colour then becomes one <path>.
//
// An animated character is a stack of <g> groups that css-src/app.css shows in turn:
//   b0, b1 ...  the body in each frame        head  the head, moved up and down with the body
//   blink       the closed eyes, inside head
package web;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import model.Avatar;
import model.Wardrobe;

final class HeroSprite {

    private static final int LEFT = (SpriteData.CANVAS_W - SpriteData.AVATAR_W) / 2; // canvas columns left of the shown box
    private static final int CHEER_FRAMES = 5;

    private HeroSprite() {}

    /** A grid of colours; null = see-through. */
    private static final class Frame {
        final String[][] px = new String[SpriteData.AVATAR_H][SpriteData.CANVAS_W];

        void paint(String layer, Map<Character, String> palette) {
            SpriteData.Layer l = SpriteData.HERO_LAYERS.get(layer);
            for (int y = 0; y < l.rows().length; y++) {
                String row = l.rows()[y];
                for (int x = 0; x < row.length(); x++) {
                    char c = row.charAt(x);
                    if (c == '_') px[l.y() + y][l.x() + x] = null; // hats rub out the hair above them
                    else if (palette.containsKey(c)) px[l.y() + y][l.x() + x] = palette.get(c);
                }
            }
        }

        /** Only the pixels that differ from the other frame. */
        Frame minus(Frame other) {
            Frame f = new Frame();
            for (int y = 0; y < px.length; y++) {
                for (int x = 0; x < px[y].length; x++) {
                    if (px[y][x] != null && !px[y][x].equals(other.px[y][x])) f.px[y][x] = px[y][x];
                }
            }
            return f;
        }

        /** One <path> per colour, made of one-pixel-high runs. */
        void write(StringBuilder sb) {
            Map<String, StringBuilder> paths = new LinkedHashMap<>();
            for (int y = 0; y < px.length; y++) {
                int x = 0;
                while (x < px[y].length) {
                    String fill = px[y][x];
                    int n = 1;
                    while (x + n < px[y].length && Objects.equals(px[y][x + n], fill)) n++;
                    if (fill != null) {
                        paths.computeIfAbsent(fill, k -> new StringBuilder())
                             .append('M').append(x).append(' ').append(y).append('h').append(n).append("v1h-").append(n).append('z');
                    }
                    x += n;
                }
            }
            paths.forEach((fill, d) -> sb.append("<path fill=\"").append(fill).append("\" d=\"").append(d).append("\"/>"));
        }
    }

    /** A character standing still: the canvas rows cropTop ... cropTop + cropRows and the columns from cropLeft. */
    static String still(Avatar a, int scale, int cropLeft, int cropTop, int cropCols, int cropRows) {
        Frame f = body(a, "");
        paintHead(f, a, "");
        StringBuilder sb = open(scale, cropLeft, cropTop, cropCols, cropRows, "", null);
        f.write(sb);
        return sb.append("</svg>").toString();
    }

    static String still(Avatar a, int scale, int cropTop, int cropRows) {
        return still(a, scale, LEFT, cropTop, SpriteData.AVATAR_W, cropRows);
    }

    /** Breathing and blinking. It only moves inside an element with the class "hero-sprite". */
    static String idle(Avatar a, int scale, String cls) {
        return animated(a, scale, "hero-idle" + (cls.isEmpty() ? "" : " " + cls), List.of("", "-breath"), "", "-blink");
    }

    /** Both fists in the air. */
    static String cheer(Avatar a, int scale) {
        List<String> frames = new ArrayList<>();
        for (int i = 1; i <= CHEER_FRAMES; i++) frames.add("-cheer" + i);
        return animated(a, scale, "hero-sprite hero-cheer", frames, "-cheer", null);
    }

    private static String animated(Avatar a, int scale, String cls, List<String> frames, String face, String blink) {
        StringBuilder sb = open(scale, LEFT, 0, SpriteData.AVATAR_W, SpriteData.AVATAR_H, cls, "Your character");
        for (int i = 0; i < frames.size(); i++) {
            sb.append("<g class=\"b").append(i).append("\">");
            body(a, frames.get(i)).write(sb);
            sb.append("</g>");
        }
        Frame head = new Frame();
        paintHead(head, a, face);
        sb.append("<g class=\"head\">");
        head.write(sb);
        if (blink != null) {
            Frame closed = new Frame();
            paintHead(closed, a, blink);
            sb.append("<g class=\"blink\">");
            closed.minus(head).write(sb);
            sb.append("</g>");
        }
        return sb.append("</g></svg>").toString();
    }

    private static StringBuilder open(int scale, int x, int y, int w, int h, String cls, String title) {
        StringBuilder sb = new StringBuilder(24_000);
        return sb.append("<svg class=\"sprite").append(cls.isEmpty() ? "" : " " + cls)
                .append("\" width=\"").append(w * scale).append("\" height=\"").append(h * scale)
                .append("\" viewBox=\"").append(x).append(' ').append(y).append(' ').append(w).append(' ').append(h)
                .append("\" shape-rendering=\"crispEdges\"")
                .append(title == null ? " aria-hidden=\"true\">" : " role=\"img\" aria-label=\"" + title + "\">");
    }

    /** The outfit with its arms and legs, in one frame ("" = standing still). */
    private static Frame body(Avatar a, String frame) {
        Frame f = new Frame();
        Wardrobe.Item outfit = Wardrobe.find("outfit/" + a.item("outfit"));
        f.paint(outfit.getId() + frame, palette(a, outfit));
        return f;
    }

    /** The head and everything worn on it, in draw order. */
    private static void paintHead(Frame f, Avatar a, String face) {
        f.paint("body/base", palette(a, null));
        List<Wardrobe.Item> worn = new ArrayList<>();
        for (Wardrobe.Category c : Wardrobe.CATEGORIES) {
            String key = a.item(c.getKey());
            if (key != null && !c.getKey().equals("outfit")) worn.add(Wardrobe.find(c.getKey() + "/" + key));
        }
        worn.sort(Comparator.comparingInt(it -> it.getZ() > 0 ? it.getZ() : Wardrobe.category(it.getCategory()).getZ()));
        for (Wardrobe.Item it : worn) {
            f.paint(it.getId() + (it.getCategory().equals("eyes") ? face : ""), palette(a, it));
        }
    }

    /** letter -> colour: the player's own colours, then the item's, then the chosen variant's. */
    private static Map<Character, String> palette(Avatar a, Wardrobe.Item it) {
        Wardrobe.Shade skin = Wardrobe.SKINS.get(a.getSkin());
        Wardrobe.Shade hair = Wardrobe.HAIR_COLORS.get(a.getHairColor());
        Map<Character, String> p = new HashMap<>(Wardrobe.BASE);
        p.putAll(skin.palette());
        p.putAll(hair.palette());
        p.putAll(Wardrobe.EYE_COLORS.get(a.getEyeColor()).palette());
        p.put('e', mix(hair.palette().get('H'), skin.palette().get('s'))); // short hair over skin at the temples
        if (it != null) {
            p.putAll(it.getPalette());
            if (!it.getColors().isEmpty()) p.putAll(it.getColors().get(a.tint(it.getCategory())).getPalette());
        }
        return p;
    }

    /** The colour halfway between two "#rrggbb" colours. */
    private static String mix(String a, String b) {
        int x = Integer.parseInt(a.substring(1), 16);
        int y = Integer.parseInt(b.substring(1), 16);
        return String.format("#%06x", ((x & 0xfefefe) >> 1) + ((y & 0xfefefe) >> 1));
    }
}
