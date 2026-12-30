// The saved look (model.Avatar) and drawing it.
package web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import model.Avatar;
import model.Wardrobe;

class AvatarTest {

    // exactly what the Next.js version stored (JSON.stringify)
    static final String FROM_NEXT = "{\"skin\":2,\"hairColor\":5,\"eyeColor\":1,\"items\":{\"hair\":\"spiky\",\"eyes\":\"sharp\","
            + "\"outfit\":\"deel\",\"hat\":null,\"glasses\":null,\"extra\":\"scarf\"},\"tint\":{\"outfit\":2,\"extra\":1}}";

    @Test
    void readsAndWritesTheSameFormatAsTheNextVersion() {
        Avatar a = Avatar.parse(FROM_NEXT);
        assertEquals(FROM_NEXT, a.toJson());
        assertEquals("deel", a.item("outfit"));
        assertEquals(2, a.tint("outfit"));
        assertNull(a.item("glasses"));
    }

    @Test
    void badInputBecomesTheDefaultLook() {
        String normal = Avatar.parse(null).toJson();
        assertEquals(normal, Avatar.parse("not json <script>").toJson());
        Avatar a = Avatar.parse("{\"skin\":99,\"items\":{\"hair\":\"../x\",\"eyes\":null},\"tint\":{\"outfit\":50}}");
        assertEquals(normal, a.toJson());
    }

    @Test
    void paidItemsNeedToBeOwned() {
        assertEquals("short", Avatar.parse(FROM_NEXT, id -> false).item("hair"));
        assertEquals("spiky", Avatar.parse(FROM_NEXT, id -> true).item("hair"));
    }

    @Test
    void everyShopItemHasArtworkAndDraws() {
        for (Wardrobe.Item it : Wardrobe.ITEMS) {
            assertTrue(SpriteData.HERO_LAYERS.containsKey(it.getId()), "no pixel art for " + it.getId());
            for (int i = 0; i < Math.max(1, it.getColors().size()); i++) {
                Avatar a = Avatar.parse(null).withItem(it.getCategory(), it.getKey()).withTint(it.getCategory(), i);
                assertTrue(Fn.preview(a.toJson()).contains("<path"));
                assertTrue(Fn.cheer(a.toJson(), 1).contains("<g class=\"b4\">"));
            }
        }
    }

    @Test
    void everyLetterInTheArtworkHasAColour() {
        // letters that only one kind of item may use; every other letter belongs to the shared palette
        String shared = "SsdlMmHhJBePpWwnFfxRCcTtv";
        for (Wardrobe.Item it : Wardrobe.ITEMS) {
            for (int i = 0; i < Math.max(1, it.getColors().size()); i++) {
                String own = it.getPalette().keySet().toString()
                        + (it.getColors().isEmpty() ? "" : it.getColors().get(i).getPalette().keySet());
                for (var layer : SpriteData.HERO_LAYERS.entrySet()) {
                    if (!layer.getKey().equals(it.getId()) && !layer.getKey().startsWith(it.getId() + "-")) continue;
                    for (String row : layer.getValue().rows()) {
                        for (char c : row.toCharArray()) {
                            assertTrue(c == '.' || c == '_' || shared.indexOf(c) >= 0 || own.indexOf(c) >= 0,
                                    layer.getKey() + " uses '" + c + "', which has no colour");
                        }
                    }
                }
            }
        }
    }

    @Test
    void savedLooksKeepTheirItemsAndColours() {
        for (Wardrobe.Item it : Wardrobe.ITEMS) {
            for (int i = 0; i < Math.max(1, it.getColors().size()); i++) {
                Avatar a = Avatar.parse(FROM_NEXT).withItem(it.getCategory(), it.getKey());
                String saved = (it.getColors().isEmpty() ? a : a.withTint(it.getCategory(), i)).toJson();
                assertEquals(saved, Avatar.parse(saved, id -> true).toJson());
            }
        }
    }
}
