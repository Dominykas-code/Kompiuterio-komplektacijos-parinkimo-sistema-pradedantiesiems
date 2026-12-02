import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Atmintyje laikomos komplektacijos. Visos skaitymo ir keitimo operacijos tikrina tenantId.
public class BuildStore {
    public record SavedBuild(String id, String tenantId, String label, Build build) { }

    private final Map<String, SavedBuild> data = new LinkedHashMap<>();
    private final Map<String, Integer> counters = new LinkedHashMap<>();

    public SavedBuild save(String tenant, String label, Build build) {
        int number = counters.getOrDefault(tenant, 0) + 1;
        counters.put(tenant, number);
        String id = tenant + "-" + String.format("%03d", number);
        SavedBuild item = new SavedBuild(id, tenant, label, build);
        data.put(id, item);
        return item;
    }

    public SavedBuild find(String tenant, String id) {
        SavedBuild item = data.get(id);
        return item != null && item.tenantId().equals(tenant) ? item : null;
    }

    public List<SavedBuild> list(String tenant) {
        List<SavedBuild> result = new ArrayList<>();
        for (SavedBuild item : data.values()) if (item.tenantId().equals(tenant)) result.add(item);
        return result;
    }

    public boolean rename(String tenant, String id, String label) {
        SavedBuild item = find(tenant, id); // Svarbu: naudoti filtruota paieska!
        if (item == null) return false;
        data.put(id, new SavedBuild(id, tenant, label, item.build()));
        return true;
    }
}
