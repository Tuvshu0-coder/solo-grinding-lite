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
        assertEquals("messy", Avatar.parse(FROM_NEXT, id -> false).item("hair"));
        assertEquals("spiky", Avatar.parse(FROM_NEXT, id -> true).item("hair"));
    }

    @Test
    void everyShopItemHasArtworkAndDraws() {
        for (Wardrobe.Item it : Wardrobe.ITEMS) {
            assertTrue(SpriteData.AVATAR_LAYERS.containsKey(it.getId()), "no pixel art for " + it.getId());
            for (int i = 0; i < Math.max(1, it.getColors().size()); i++) {
                Avatar a = Avatar.parse(null).withItem(it.getCategory(), it.getKey()).withTint(it.getCategory(), i);
                assertTrue(Fn.preview(a.toJson()).contains("<rect"));
            }
        }
    }
}
