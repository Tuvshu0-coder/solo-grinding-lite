// End-to-end checks of the game engine against a throwaway database
// (same scenarios as the original scripts/integration-test.ts).
package service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import dao.LevelDAO;
import dao.QuestDAO;
import dao.SubjectDAO;
import dao.TaskDAO;
import dao.UserDAO;
import dao.XpLogDAO;
import model.Avatar;
import model.CompleteResult;
import model.DailyQuest;
import model.GoalType;
import model.Task;
import model.TaskStatus;
import model.TaskType;
import model.User;
import model.XpSource;
import util.Rules;
import util.DBManager;
import util.MnTime;

class GameServiceTest {

    static final Duration HOUR = Duration.ofHours(1);
    static final Duration DAY = Duration.ofDays(1);
    static final Instant NOW = Instant.now();
    static int counter;

    record Player(int userId, int subjectId) {}

    @BeforeAll
    static void freshDatabase() throws Exception {
        DBManager.useTestDatabase();
        try (Connection con = DBManager.getConnection(); Statement st = con.createStatement()) {
            st.executeUpdate("DROP ALL OBJECTS"); // in-memory test database, never the real file
        }
        DbSetup.ensure(); // creates the tables from schema.sql
    }

    static int maxId(Connection con, String table) throws SQLException {
        try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery("SELECT MAX(id) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    static Instant ago(Duration d) { return NOW.minus(d); }
    static Instant ahead(Duration d) { return NOW.plus(d); }

    static Player player() throws Exception {
        return DBManager.transaction(con -> {
            int id = new UserDAO(con).insert("t" + System.nanoTime() + "_" + counter++, "x", "STUDENT", NOW);
            new SubjectDAO(con).insert(id, "Test");
            return new Player(id, maxId(con, "Subject"));
        });
    }

    static int task(Player p, Instant createdAt, Instant deadline, TaskType type) throws Exception {
        return DBManager.transaction(con -> {
            new TaskDAO(con).insert(p.subjectId(), "t", type, deadline, createdAt);
            return maxId(con, "Task");
        });
    }

    static CompleteResult complete(Player p, int taskId, Instant at) throws Exception {
        return DBManager.transaction(con -> {
            try {
                return new GameService(con).completeTask(p.userId(), taskId, at);
            } catch (GameException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    static <T> T read(DBManager.Work<T> w) throws Exception {
        return DBManager.read(w);
    }

    @Test
    void specExampleTenDayTaskOnDayThreeGives75Xp() throws Exception {
        Player p = player();
        CompleteResult r = complete(p, task(p, ago(DAY.multipliedBy(3)), ahead(DAY.multipliedBy(7)), TaskType.HOMEWORK), NOW);
        assertEquals(1.5, r.getMultiplier());
        assertEquals(75, r.getGranted());
    }

    @Test
    void paddingIsBlocked() throws Exception {
        Player p = player();
        CompleteResult r = complete(p, task(p, NOW, ahead(DAY.multipliedBy(30)), TaskType.HOMEWORK), NOW);
        assertEquals(1.0, r.getMultiplier());
    }

    @Test
    void threeEarlyBonusesPerDayAndTheDailyCapHolds() throws Exception {
        Player p = player();
        double[] mults = new double[8];
        for (int i = 0; i < 8; i++) {
            mults[i] = complete(p, task(p, ago(DAY.multipliedBy(2)), ahead(DAY.multipliedBy(10)), TaskType.HOMEWORK), NOW)
                    .getMultiplier();
        }
        assertEquals(1.5, mults[0]);
        assertEquals(1.5, mults[1]);
        assertEquals(1.5, mults[2]);
        assertEquals(1.0, mults[3]);
        int today = read(con -> new GameService(con).xpToday(p.userId(), NOW));
        assertTrue(today <= 400, "today=" + today);
        assertEquals(today, read(con -> new UserDAO(con).findById(p.userId())).getTotalXp());
    }

    @Test
    void lateTaskBecomesLateGivesX02AndNoStreak() throws Exception {
        Player p = player();
        int t = task(p, ago(DAY.multipliedBy(5)), ago(DAY.multipliedBy(2)), TaskType.HOMEWORK);
        read(con -> { new GameService(con).runMaintenance(NOW); return null; });
        assertEquals(TaskStatus.LATE, read(con -> new TaskDAO(con).findOwned(t, p.userId())).getStatus());
        assertEquals(0.2, complete(p, t, NOW).getMultiplier());
        assertEquals(0, read(con -> new UserDAO(con).findById(p.userId())).getStreak());
    }

    @Test
    void streakGrowsAcrossDaysAndResetsAfterASkippedDay() throws Exception {
        Player p = player();
        complete(p, task(p, ago(DAY.multipliedBy(3)), ahead(DAY.multipliedBy(5)), TaskType.HOMEWORK), ago(DAY));
        complete(p, task(p, ago(DAY.multipliedBy(3)), ahead(DAY.multipliedBy(5)), TaskType.HOMEWORK), NOW);
        assertEquals(2, read(con -> new UserDAO(con).findById(p.userId())).getStreak());
        read(con -> {
            new UserDAO(con).setStreak(p.userId(), 2, "2000-01-01");
            new GameService(con).runMaintenance(NOW);
            return null;
        });
        assertEquals(0, read(con -> new UserDAO(con).findById(p.userId())).getStreak());
    }

    @Test
    void threeDifferentPossibleDailyQuestsOncePerDay() throws Exception {
        Player p = player();
        task(p, ago(DAY.multipliedBy(2)), ahead(DAY.multipliedBy(10)), TaskType.LAB);
        for (int i = 0; i < 2; i++) { // the second call must not add more
            DBManager.transaction(con -> { new GameService(con).ensureDailyQuests(p.userId(), NOW); return null; });
        }
        List<DailyQuest> qs = read(con -> new QuestDAO(con).findDaily(p.userId(), MnTime.dayKey(NOW), false));
        assertEquals(3, qs.size());
        Set<GoalType> types = new HashSet<>();
        for (DailyQuest q : qs) types.add(q.getTemplate().getGoalType());
        assertEquals(3, types.size());
        assertFalse(types.contains(GoalType.CLEAR_OVERDUE), "impossible quest assigned");
    }

    @Test
    void simultaneousRequestsAssignOneSetOfDailyQuests() throws Exception {
        Player p = player();
        task(p, ago(DAY.multipliedBy(2)), ahead(DAY.multipliedBy(10)), TaskType.LAB);
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            Callable<Object> assign = () -> DBManager.transaction(con -> {
                new GameService(con).ensureDailyQuests(p.userId(), NOW);
                return null;
            });
            for (Future<Object> f : pool.invokeAll(Collections.nCopies(4, assign))) f.get();
        }
        assertEquals(3, read(con -> new QuestDAO(con).findDaily(p.userId(), MnTime.dayKey(NOW), false)).size());
    }

    @Test
    void databaseKeepsOldBehaviour() throws Exception {
        String name = "CaseUser" + System.nanoTime() % 100000;
        read(con -> { new UserDAO(con).insert(name, "x", "STUDENT", NOW); return null; });
        assertNull(read(con -> new UserDAO(con).findByUsername(name.toLowerCase()))); // logins are case-sensitive
        assertEquals(1, read(con -> new UserDAO(con).findStudents(name.toLowerCase())).size()); // admin search is not
        assertEquals(0, read(con -> new UserDAO(con).findStudents("%")).size()); // % is searched literally
        read(con -> {
            LevelDAO levels = new LevelDAO(con);
            levels.save(61, 80000, "S");
            levels.save(61, 90000, "A"); // second save updates
            levels.insertIfMissing(61, 1, "E"); // seed never overwrites
            assertEquals(90000, levels.find(61).getMinXp());
            new UserDAO(con).recomputeAllLevels();
            return null;
        });
    }

    @Test
    void xpEarnsCoinsAndTheShopNeverOverspends() throws Exception {
        Player p = player();
        complete(p, task(p, ago(DAY.multipliedBy(3)), ahead(DAY.multipliedBy(7)), TaskType.HOMEWORK), NOW);
        User earned = read(con -> new UserDAO(con).findById(p.userId()));
        assertTrue(earned.getCoins() > 0);
        assertEquals(earned.getTotalXp(), earned.getCoins()); // one coin per XP

        assertEquals("Not enough coins. Complete tasks to earn more.", refusal(p, "hat/crown")); // 2000 coins
        assertEquals("This item can't be bought.", refusal(p, "hair/short"));                    // free
        assertEquals("This item can't be bought.", refusal(p, "hat/nothing"));

        read(con -> { new UserDAO(con).addXp(p.userId(), 300); return null; });
        int before = read(con -> new UserDAO(con).findById(p.userId())).getCoins();
        assertNull(refusal(p, "hair/long")); // 300 coins
        assertEquals(before - 300, read(con -> new UserDAO(con).findById(p.userId())).getCoins());
        assertEquals("You already own this item.", refusal(p, "hair/long"));

        // saving keeps what is owned and takes off what is not
        String look = Avatar.parse(null).withItem("hair", "long").withItem("hat", "crown").toJson();
        DBManager.transaction(con -> { new ShopService(con).saveAvatar(p.userId(), look); return null; });
        Avatar saved = Avatar.parse(read(con -> new UserDAO(con).findById(p.userId())).getAvatar());
        assertEquals("long", saved.item("hair"));
        assertNull(saved.item("hat"));
    }

    /** The shop's error message for buying this item, or null if the purchase worked. */
    static String refusal(Player p, String itemId) throws Exception {
        return DBManager.transaction(con -> {
            try {
                new ShopService(con).buy(p.userId(), itemId, NOW);
                return null;
            } catch (GameException e) {
                return e.getMessage();
            }
        });
    }

    @Test
    void finishingSomeoneElsesTaskIsRefused() throws Exception {
        Player owner = player();
        Player other = player();
        int t = task(owner, ago(DAY), ahead(DAY), TaskType.HOMEWORK);
        GameException e = null;
        try (Connection con = DBManager.getConnection()) {
            new GameService(con).completeTask(other.userId(), t, NOW);
        } catch (GameException ex) {
            e = ex;
        }
        assertEquals("Task not found.", e == null ? null : e.getMessage());
        Task stillOpen = read(con -> new TaskDAO(con).findOwned(t, owner.userId()));
        assertEquals(TaskStatus.TODO, stillOpen.getStatus());
    }

    static User user(Player p) throws Exception {
        return read(con -> new UserDAO(con).findById(p.userId()));
    }

    static void maintenance(Instant at) throws Exception {
        DBManager.transaction(con -> {
            new GameService(con).runMaintenance(at);
            return null;
        });
    }

    @Test
    void healthOverdueHurtsOnceAndOnTimeFinishHeals() throws Exception {
        Player p = player();
        assertEquals(Rules.MAX_HP, user(p).getHp());
        task(p, ago(DAY.multipliedBy(2)), ago(HOUR), TaskType.HOMEWORK);
        maintenance(NOW);
        maintenance(NOW); // the task is LATE now: no second hit
        assertEquals(Rules.MAX_HP - Rules.OVERDUE_DAMAGE, user(p).getHp());

        CompleteResult r = complete(p, task(p, ago(DAY), ahead(DAY.multipliedBy(5)), TaskType.HOMEWORK), NOW);
        int expected = r.getLeveledUpTo() != null ? Rules.MAX_HP : Rules.MAX_HP - Rules.OVERDUE_DAMAGE + Rules.ON_TIME_HEAL;
        assertEquals(expected, user(p).getHp());
    }

    @Test
    void healthAtZeroFaintsOneLevelDownWithoutCoins() throws Exception {
        Player p = player();
        DBManager.transaction(con -> {
            new UserDAO(con).addXp(p.userId(), Rules.defaultMinXp(3) + 5);
            new GameService(con).updateLevel(p.userId());
            return null;
        });
        assertEquals(3, user(p).getLevelId());

        DBManager.transaction(con -> {
            new GameService(con).hurt(p.userId(), Rules.MAX_HP);
            return null;
        });
        User u = user(p);
        assertEquals(2, u.getLevelId());
        assertEquals(Rules.defaultMinXp(2), u.getTotalXp());
        assertEquals(0, u.getCoins());
        assertEquals(Rules.MAX_HP, u.getHp());
        assertTrue(u.isFainted());
    }

    @Test
    void healthDrainsOncePerDayAfterTwoIdleDays() throws Exception {
        Player p = player();
        complete(p, task(p, ago(DAY.multipliedBy(7)), ahead(DAY.multipliedBy(5)), TaskType.HOMEWORK), ago(DAY.multipliedBy(6)));
        DBManager.transaction(con -> {
            new UserDAO(con).setHp(p.userId(), Rules.MAX_HP);
            new UserDAO(con).setHpCheckedDay(p.userId(), MnTime.dayKey(ago(DAY.multipliedBy(6))));
            new GameService(con).drainIdle(p.userId(), NOW);
            new GameService(con).drainIdle(p.userId(), NOW); // same day: nothing more
            return null;
        });
        // finished 6 days ago: 2 grace days, then 4 days drain (3, 2 and 1 day ago, and today)
        assertEquals(Rules.MAX_HP - 4 * Rules.IDLE_DAMAGE, user(p).getHp());
    }
}
