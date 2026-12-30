// User = one row of the "User" table, plus the rank joined in for display.
package model;

import java.time.Instant;

public class User {
    private final int id;
    private final String username;
    private final String passwordHash; // bcrypt; never shown anywhere
    private final String role;         // "STUDENT" or "ADMIN"
    private final int levelId;
    private final String rank;         // from the Level table: E, D, C, B, A, S
    private final int totalXp;
    private final int streak;
    private final String lastActiveDate; // Mongolia day of the last on-time finish
    private final boolean suspended;
    private final Instant createdAt;
    private String avatar;               // the character's look as JSON; null = not created yet
    private int coins;                   // earned 1:1 with XP, spent in the character shop
    private int hp;                      // health, 0..Rules.MAX_HP
    private String hpCheckedDay;         // Mongolia day the idle drain last ran; null = never
    private boolean fainted;             // HP hit 0 since the dashboard last said so

    public User(int id, String username, String passwordHash, String role, int levelId, String rank,
                int totalXp, int streak, String lastActiveDate, boolean suspended,
                Instant createdAt) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.levelId = levelId;
        this.rank = rank;
        this.totalXp = totalXp;
        this.streak = streak;
        this.lastActiveDate = lastActiveDate;
        this.suspended = suspended;
        this.createdAt = createdAt;
    }

    public int getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getRole() { return role; }
    public boolean isAdmin() { return "ADMIN".equals(role); }
    public int getLevelId() { return levelId; }
    public String getRank() { return rank; }
    public int getTotalXp() { return totalXp; }
    public int getStreak() { return streak; }
    public String getLastActiveDate() { return lastActiveDate; }
    public boolean isSuspended() { return suspended; }
    public Instant getCreatedAt() { return createdAt; }
    public String getAvatar() { return avatar; }
    public int getCoins() { return coins; }
    public int getHp() { return hp; }
    public String getHpCheckedDay() { return hpCheckedDay; }
    public boolean isFainted() { return fainted; }

    public void setHealth(int hp, String hpCheckedDay, boolean fainted) {
        this.hp = hp;
        this.hpCheckedDay = hpCheckedDay;
        this.fainted = fainted;
    }

    public void setCharacter(String avatar, int coins) {
        this.avatar = avatar;
        this.coins = coins;
    }
}
