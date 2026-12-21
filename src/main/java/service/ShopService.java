// ShopService: saving a character's look and buying items with coins.
// Callers run it inside DBManager.transaction(...), so paying and receiving happen together.
package service;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Set;

import dao.UserDAO;
import model.Avatar;
import model.Wardrobe;

public class ShopService {

    private final UserDAO users;

    public ShopService(Connection con) {
        users = new UserDAO(con);
    }

    /** Saves the look. Paid items the player doesn't own are taken off first. */
    public void saveAvatar(int userId, String json) throws SQLException {
        Set<String> owned = users.ownedItems(userId);
        users.setAvatar(userId, Avatar.parse(json, owned::contains).toJson());
    }

    /** Buys one shop item and returns it. */
    public Wardrobe.Item buy(int userId, String itemId, Instant now) throws SQLException, GameException {
        Wardrobe.Item item = Wardrobe.find(itemId);
        if (item == null || item.getPrice() <= 0) throw new GameException("This item can't be bought.");
        if (users.ownedItems(userId).contains(itemId)) throw new GameException("You already own this item.");
        // the coins are only taken if the balance covers the price, so nobody can overspend
        if (!users.spendCoins(userId, item.getPrice()))
            throw new GameException("Not enough coins. Complete tasks to earn more.");
        users.addOwnedItem(userId, itemId, now);
        return item;
    }
}
