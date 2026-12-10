// Viena organizacijos taisyklė; ji nepriklauso nuo HTML ar HTTP.
public record TenantSettings(int maxBudget) {
    public static final int DEFAULT_MAX = 10000;
    public TenantSettings {
        if (maxBudget < 1 || maxBudget > DEFAULT_MAX)
            throw new IllegalArgumentException("LIMIT: Leistinas limitas 1–10000 EUR.");
    }
    public int effectiveBudget(int requested) {
        return Math.min(requested, maxBudget);
    }
}
