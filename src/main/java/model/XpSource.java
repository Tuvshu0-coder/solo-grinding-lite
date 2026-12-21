// Where a row of XP history came from.
package model;

public enum XpSource {
    TASK("Task"),
    QUEST("Daily quest"),
    ACHIEVEMENT("Achievement"),
    GUILD_QUEST("Guild quest"), // guilds are gone; kept so old XP history still loads
    AI_QUIZ("AI quiz"),
    QUIZ("Homework quiz");

    private final String label;

    XpSource(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
