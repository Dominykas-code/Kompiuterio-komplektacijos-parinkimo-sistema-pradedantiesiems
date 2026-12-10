import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.io.*;
import java.nio.file.*;
import java.nio.channels.FileChannel;
import java.util.function.Function;

// II etapo metodai išliko. III etape būsena saugoma bendrame faile.
public class BuildStore {
    public record SavedBuild(String id, String tenantId, String label, Build build) implements Serializable { }

    private static class State implements Serializable {
        private static final long serialVersionUID = 1L;
        Map<String, SavedBuild> data = new LinkedHashMap<>();
        Map<String, Integer> counters = new LinkedHashMap<>();
        Map<String, Integer> limits = new LinkedHashMap<>();
    }

    private final Path directory;
    private final State memory = new State();

    // Senieji II etapo testai naudoja atmintį, serveris – diską.
    public BuildStore() { directory = null; }
    public BuildStore(Path directory) { this.directory = directory; }

    private synchronized <T> T access(boolean write, Function<State, T> operation) {
        if (directory == null) return operation.apply(memory);
        try {
            Files.createDirectories(directory);
            // Užraktas bendras procesams. Nuskaitome naujausią būseną kiekvienai operacijai.
            try (FileChannel channel = FileChannel.open(directory.resolve("store.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 var lock = channel.lock()) {
                Path file = directory.resolve("store.bin");
                State state = new State();
                if (Files.exists(file)) {
                    try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(file))) {
                        state = (State) in.readObject();
                    }
                }
                T result = operation.apply(state);
                if (write) {
                    Path temp = Files.createTempFile(directory, "store-", ".tmp");
                    try {
                        try (ObjectOutputStream out = new ObjectOutputStream(Files.newOutputStream(temp))) {
                            out.writeObject(state);
                        }
                        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                    } finally { Files.deleteIfExists(temp); }
                }
                return result;
            }
        } catch (IOException | ClassNotFoundException e) {
            throw new IllegalStateException("Duomenų saugyklos klaida", e);
        }
    }

    private SavedBuild add(State state, String tenant, String label, Build build) {
        int number = state.counters.getOrDefault(tenant, 0) + 1;
        state.counters.put(tenant, number);
        String id = tenant + "-" + String.format("%03d", number);
        SavedBuild item = new SavedBuild(id, tenant, label, build);
        state.data.put(id, item);
        return item;
    }

    public SavedBuild save(String tenant, String label, Build build) {
        return access(true, state -> add(state, tenant, label, build));
    }

    public void seed(String tenant, String label, Build build) {
        access(true, state -> {
            if (!state.counters.containsKey(tenant)) add(state, tenant, label, build);
            return null;
        });
    }

    private SavedBuild find(State state, String tenant, String id) {
        SavedBuild item = state.data.get(id);
        return item != null && item.tenantId().equals(tenant) ? item : null;
    }

    public SavedBuild find(String tenant, String id) {
        return access(false, state -> find(state, tenant, id));
    }

    public List<SavedBuild> list(String tenant) {
        return access(false, state -> {
            List<SavedBuild> result = new ArrayList<>();
            for (SavedBuild item : state.data.values()) if (item.tenantId().equals(tenant)) result.add(item);
            return result;
        });
    }

    public boolean rename(String tenant, String id, String label) {
        return access(true, state -> {
            SavedBuild item = find(state, tenant, id);
            if (item == null) return false;
            state.data.put(id, new SavedBuild(id, tenant, label, item.build()));
            return true;
        });
    }

    public TenantSettings settings(String tenant) {
        return access(false, state -> new TenantSettings(state.limits.getOrDefault(tenant, TenantSettings.DEFAULT_MAX)));
    }

    public void setSettings(String tenant, TenantSettings settings) {
        access(true, state -> { state.limits.put(tenant, settings.maxBudget()); return null; });
    }
}
