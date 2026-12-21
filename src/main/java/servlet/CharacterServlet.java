// CharacterServlet: the character creator and coin shop.
//  /welcome  = first screen after sign-up (no sidebar)     /character = the shop later on
// Trying something on is just a link: the whole look travels in ?look=..., the page is drawn again
// with it, and nothing is saved until "Save" (POST /character/save).
package servlet;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dao.UserDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.Avatar;
import model.User;
import model.Wardrobe;
import service.GameException;
import service.ShopService;
import util.DBManager;
import web.Fn;

@WebServlet({"/character", "/welcome", "/character/save", "/character/buy"})
public class CharacterServlet extends BaseServlet {

    /** A category tab. */
    public static final class Tab {
        private final String key, label, href;
        private final boolean on;

        Tab(String key, String label, String href, boolean on) {
            this.key = key;
            this.label = label;
            this.href = href;
            this.on = on;
        }

        public String getKey() { return key; }
        public String getLabel() { return label; }
        public String getHref() { return href; }
        public boolean isOn() { return on; }
    }

    /** A colour button. */
    public static final class Swatch {
        private final String name, hex, href;
        private final boolean on;

        Swatch(String name, String hex, String href, boolean on) {
            this.name = name;
            this.hex = hex;
            this.href = href;
            this.on = on;
        }

        public String getName() { return name; }
        public String getHex() { return hex; }
        public String getHref() { return href; }
        public boolean isOn() { return on; }
    }

    /** A titled row of colour buttons; "chosen" is the name of the selected colour. */
    public static final class Swatches {
        private final String label;
        private final List<Swatch> list;

        Swatches(String label, List<Swatch> list) {
            this.label = label;
            this.list = list;
        }

        public String getLabel() { return label; }
        public List<Swatch> getList() { return list; }
        public String getChosen() { return list.stream().filter(Swatch::isOn).map(Swatch::getName).findFirst().orElse(""); }
    }

    /** An option card in the shop. item = null is the "None" card. */
    public static final class Card {
        private final String key, name, href, art;
        private final int price;
        private final boolean on, mine;

        Card(String key, String name, String href, String art, int price, boolean on, boolean mine) {
            this.key = key;
            this.name = name;
            this.href = href;
            this.art = art;
            this.price = price;
            this.on = on;
            this.mine = mine;
        }

        public String getKey() { return key; }
        public String getName() { return name; }
        public String getHref() { return href; }
        public String getArt() { return art; }
        public int getPrice() { return price; }
        public boolean isOn() { return on; }
        public boolean isMine() { return mine; }
        public boolean isNone() { return key.equals("none"); }
    }

    @Override
    protected void get(HttpServletRequest req, HttpServletResponse res) throws Exception {
        User user = user(req);
        String page = req.getServletPath();
        if (!page.equals("/welcome") && !page.equals("/character")) {
            go(req, res, "/character");
            return;
        }
        if (page.equals("/welcome") && user.getAvatar() != null) {
            go(req, res, "/");
            return;
        }
        Set<String> owned = DBManager.read(con -> new UserDAO(con).ownedItems(user.getId()));
        String look = str(req, "look");
        Avatar a = Avatar.parse(look.isEmpty() ? user.getAvatar() : look);
        Wardrobe.Category cat = Wardrobe.category(str(req, "tab"));
        String tab = cat == null ? "body" : cat.getKey();
        String base = req.getContextPath() + page;

        List<Tab> tabs = new ArrayList<>();
        tabs.add(new Tab("body", "Looks", link(base, "body", a), tab.equals("body")));
        for (Wardrobe.Category c : Wardrobe.CATEGORIES) {
            tabs.add(new Tab(c.getKey(), c.getLabel(), link(base, c.getKey(), a), tab.equals(c.getKey())));
        }

        // worn items that still have to be bought block saving
        List<String> unpaid = new ArrayList<>();
        for (Wardrobe.Category c : Wardrobe.CATEGORIES) {
            Wardrobe.Item it = worn(a, c.getKey());
            if (it != null && !has(it, owned)) unpaid.add(it.getName());
        }

        List<Swatches> swatches = new ArrayList<>();
        if (cat == null) {
            swatches.add(shades("Skin", "skin", Wardrobe.SKINS, a.getSkin(), i -> link(base, tab, a.withSkin(i))));
            swatches.add(shades("Hair colour", "hair", Wardrobe.HAIR_COLORS, a.getHairColor(), i -> link(base, tab, a.withHairColor(i))));
            swatches.add(shades("Eye colour", "eye", Wardrobe.EYE_COLORS, a.getEyeColor(), i -> link(base, tab, a.withEyeColor(i))));
        } else {
            List<Card> cards = new ArrayList<>();
            String current = a.item(tab);
            if (cat.isOptional()) {
                Avatar none = a.withItem(tab, null);
                cards.add(new Card("none", "None", link(base, tab, none), thumb(none, cat), 0, current == null, true));
            }
            for (Wardrobe.Item it : Wardrobe.itemsOf(tab)) {
                boolean on = it.getKey().equals(current);
                Avatar tried = on ? a : a.withItem(tab, it.getKey());
                cards.add(new Card(it.getKey(), it.getName(), link(base, tab, tried), thumb(tried, cat),
                        it.getPrice(), on, has(it, owned)));
            }
            req.setAttribute("cards", cards);
            Wardrobe.Item it = worn(a, tab);
            if (it != null) {
                if (!it.getColors().isEmpty()) {
                    List<Swatch> list = new ArrayList<>();
                    for (int i = 0; i < it.getColors().size(); i++) {
                        Wardrobe.Variant v = it.getColors().get(i);
                        list.add(new Swatch(v.getName(), v.getHex(), link(base, tab, a.withTint(tab, i)), i == a.tint(tab)));
                    }
                    swatches.add(new Swatches("Colour", list));
                }
                if (!has(it, owned)) req.setAttribute("forSale", it);
            }
        }

        req.setAttribute("mode", page.substring(1)); // "welcome" or "character"
        req.setAttribute("tab", tab);
        req.setAttribute("tabs", tabs);
        req.setAttribute("swatches", swatches);
        req.setAttribute("unpaid", String.join(", ", unpaid));
        req.setAttribute("look", a.toJson());
        render(req, res, page.substring(1));
    }

    @Override
    protected void post(HttpServletRequest req, HttpServletResponse res) throws Exception {
        User user = user(req);
        String look = str(req, "look");
        if (req.getServletPath().equals("/character/save")) {
            DBManager.transaction(con -> {
                new ShopService(con).saveAvatar(user.getId(), look);
                return null;
            });
            if (user.getAvatar() == null) back(req, res, "/subjects", "msg", "Your character is ready! Now add your subjects.");
            else back(req, res, "/character", "msg", "Character saved.");
            return;
        }
        if (!req.getServletPath().equals("/character/buy")) {
            res.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        // back to the same tab, still wearing what was tried on
        Wardrobe.Category cat = Wardrobe.category(str(req, "tab"));
        String path = (user.getAvatar() == null ? "/welcome" : "/character") + "?tab="
                + (cat == null ? "body" : cat.getKey()) + "&look=" + encode(Avatar.parse(look).toJson());
        String[] result = DBManager.transaction(con -> {
            try {
                Wardrobe.Item item = new ShopService(con).buy(user.getId(), str(req, "item"), Instant.now());
                return new String[] {"msg", "\"" + item.getName() + "\" is yours!"};
            } catch (GameException e) {
                return new String[] {"err", e.getMessage()};
            }
        });
        back(req, res, path, result[0], result[1]);
    }

    private static Wardrobe.Item worn(Avatar a, String category) {
        String key = a.item(category);
        return key == null ? null : Wardrobe.find(category + "/" + key);
    }

    private static boolean has(Wardrobe.Item it, Set<String> owned) {
        return it.getPrice() == 0 || owned.contains(it.getId());
    }

    private static String thumb(Avatar a, Wardrobe.Category c) {
        return Fn.avatar(a, c.getScale(), c.getCropTop(), c.getCropRows());
    }

    private interface Link {
        String to(int index);
    }

    private static Swatches shades(String label, String key, List<Wardrobe.Shade> shades, int chosen, Link link) {
        List<Swatch> list = new ArrayList<>();
        for (int i = 0; i < shades.size(); i++) {
            list.add(new Swatch(shades.get(i).name(), shades.get(i).main(), link.to(i), i == chosen));
        }
        return new Swatches(label, list);
    }

    private static String link(String base, String tab, Avatar a) {
        return base + "?tab=" + tab + "&look=" + encode(a.toJson());
    }

    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
