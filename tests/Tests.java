// Automatiniai testai be isoriniu biblioteku. Paleisti su test.cmd.
public class Tests {
    private static int passed = 0;
    private static final BuildPlanner planner = new BuildPlanner();

    public static void main(String[] args) {
        run("1. Sekme: 1000 EUR => 965 EUR / 84.0", Tests::success);
        run("2. Ribinis biudzetas: 800 EUR => 786 EUR / 65.7", Tests::boundary);
        run("3. Konfliktas: RTX 5050 pakeista i RTX 5060", Tests::conflict);
        run("4. Klaida: 200 EUR => NO_BUILD", Tests::error);
        run("5. Kito kliento skaitymas ir keitimas draudziamas", Tests::isolation);
        run("6. Svetimo katalogo komponentas atmetamas", Tests::foreignPart);
        System.out.println("\nVISI TESTAI SEKME: " + passed + "/6");
    }

    private static void run(String name, Runnable test) {
        try {
            test.run();
            passed++;
            System.out.println("[OK] " + name);
        } catch (Throwable ex) {
            System.err.println("[KLAIDA] " + name + ": " + ex);
            System.exit(1); // Klaidos kodas 1, jei bent vienas testas nepraeina.
        }
    }

    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private static void success() {
        Build b = planner.recommend("pcstart", 1000, "gaming", "");
        check(b.parts().size() == 7, "Ne visi 7 komponentai");
        check(planner.compatible(b.parts()), "Nesuderinami komponentai");
        check(b.totalEur() == 965, "Kaina turi buti 965");
        check(b.score() == 84.0, "Balas turi buti 84.0");
    }

    private static void boundary() {
        Build b = planner.recommend("pcstart", 800, "gaming", "");
        check(b.totalEur() == 786, "Kaina turi buti 786");
        check(b.score() == 65.7, "Balas turi buti 65.7");
    }

    private static void conflict() {
        Build b = planner.recommend("pcstart", 1000, "gaming", "a-gpu-5050");
        check(b.totalEur() == 965, "Konflikto alternatyvos kaina");
        check(b.note().contains("KONFLIKTAS"), "Turi buti paaiskintas konfliktas");
        boolean foundAlternative = false;
        for (Part part : b.parts()) {
            if (part.id().equals("a-gpu-mid")) foundAlternative = true;
        }
        check(foundAlternative, "Nera RTX 5060 alternatyvos");
    }

    private static void error() {
        try {
            planner.recommend("pcstart", 200, "gaming", "");
            throw new AssertionError("Turi buti mesta NO_BUILD klaida");
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains("NO_BUILD"), "Neteisingas klaidos tipas");
        }
    }

    private static void isolation() {
        BuildStore store = new BuildStore();
        store.save("pcstart", "Pirmas", planner.recommend("pcstart", 1000, "gaming", ""));
        store.save("buildlab", "Antras", planner.recommend("buildlab", 1000, "gaming", ""));
        check(store.find("pcstart", "buildlab-001") == null, "Leista perskaityti svetima irasa");
        check(!store.rename("pcstart", "buildlab-001", "Pakeistas"), "Leista pakeisti svetima irasa");
        check(store.find("buildlab", "buildlab-001").label().equals("Antras"), "Svetimas irasas buvo pakeistas");
        check(store.list("pcstart").size() == 1, "Matomi svetimi irasai");
    }

    private static void foreignPart() {
        try {
            planner.recommend("pcstart", 1000, "gaming", "b-gpu-fast");
            throw new AssertionError("Svetimo kliento komponentas turi buti atmestas");
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains("PART_NOT_FOUND"), "Turi buti PART_NOT_FOUND");
        }
    }
}
