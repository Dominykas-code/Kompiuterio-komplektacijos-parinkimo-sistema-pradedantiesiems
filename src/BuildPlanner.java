import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

// Pagrindine verslo logika - parinkti suderinama, biudzeta atitinkanti derini.
public class BuildPlanner {

    // III etapas: organizacijos limitas pritaikomas prieš esamą algoritmą.
    public Build recommend(String tenant, int budget, String purpose, String preferredId, TenantSettings settings) {
        int effective = settings.effectiveBudget(budget);
        Build result = recommend(tenant, effective, purpose, preferredId);
        if (effective == budget) return result;
        return new Build(result.parts(), result.totalEur(), result.score(),
                result.note() + " Organizacijos biudžeto limitas: " + effective + " EUR (prašyta " + budget + " EUR).");
    }

    public Build recommend(String tenant, int budget, String purpose, String preferredId) {
        if (budget <= 0) throw new IllegalArgumentException("INVALID_BUDGET: Biudzetas turi buti teigiamas.");
        double[] weights = weights(purpose); // Tikriname paskirti ir gauname jos svorius.
        List<Part> catalog = DemoCatalog.forTenant(tenant);

        Part preferred = null;
        if (preferredId != null && !preferredId.isBlank()) {
            for (Part part : catalog) {
                if (part.id().equals(preferredId)) preferred = part;
            }
            if (preferred == null) throw new IllegalArgumentException("PART_NOT_FOUND: Komponento nera sio kliento kataloge.");
        }

        Build best = search(catalog, budget, weights, null);
        if (best == null) throw new IllegalArgumentException("NO_BUILD: Pagal biudzeta nera suderinamos komplektacijos.");

        // Pageidaujama dali naudojame, jeigu su ja imanoma sudaryti visa komplektacija.
        boolean preferredWasChosen = false;
        if (preferred != null) {
            for (Part part : best.parts()) {
                if (part.id().equals(preferredId)) preferredWasChosen = true;
            }
        }
        if (preferred != null && !preferredWasChosen) {
            Build forced = search(catalog, budget, weights, preferred);
            if (forced != null) return new Build(forced.parts(), forced.totalEur(), forced.score(),
                    "Pritaikytas pageidaujamas komponentas: " + preferred.name());
            Part alternative = null;
            for (Part part : best.parts()) if (part.type() == preferred.type()) alternative = part;
            return new Build(best.parts(), best.totalEur(), best.score(),
                    "KONFLIKTAS: " + preferred.name() + " netinka pagal biudzeta arba suderinamuma. " +
                    "Alternatyva: " + alternative.name());
        }
        return best;
    }

    private Build search(List<Part> catalog, int budget, double[] weights, Part forced) {
        List<List<Part>> groups = new ArrayList<>();
        for (PartType type : PartType.values()) {
            List<Part> options = new ArrayList<>();
            for (Part part : catalog) {
                if (part.type() == type && (forced == null || type != forced.type() || part.id().equals(forced.id()))) {
                    options.add(part);
                }
            }
            if (options.isEmpty()) return null;
            groups.add(options);
        }
        Best best = new Best();
        enumerate(groups, 0, new ArrayList<>(), 0, budget, weights, best);
        return best.build;
    }

    // Rekursija: prie kiekvienos kategorijos isbandome visus galimus komponentus.
    private void enumerate(List<List<Part>> groups, int index, List<Part> chosen,
                           int sum, int budget, double[] weights, Best best) {
        if (index == groups.size()) {
            if (!compatible(chosen)) return;
            double score = score(chosen, weights);
            if (best.build == null || score > best.build.score() + 0.000001 ||
                (Math.abs(score - best.build.score()) < 0.000001 && sum < best.build.totalEur())) {
                best.build = new Build(chosen, sum, score, "Patikrintas biudzetas ir komponentu suderinamumas.");
            }
            return;
        }
        for (Part part : groups.get(index)) {
            if (sum + part.priceEur() > budget) continue; // Atmetame per brangu derini.
            chosen.add(part);
            enumerate(groups, index + 1, chosen, sum + part.priceEur(), budget, weights, best);
            chosen.remove(chosen.size() - 1); // Griztame ir bandome kita varianta.
        }
    }

    public boolean compatible(List<Part> parts) {
        Map<PartType, Part> map = new EnumMap<>(PartType.class);
        for (Part part : parts) map.put(part.type(), part);
        if (map.size() != PartType.values().length) return false;

        Part cpu = map.get(PartType.CPU), mb = map.get(PartType.MOTHERBOARD);
        Part ram = map.get(PartType.RAM), gpu = map.get(PartType.GPU);
        Part psu = map.get(PartType.PSU), computerCase = map.get(PartType.CASE);

        if (cpu.socket() == null || !cpu.socket().equals(mb.socket())) return false;
        if (ram.ramType() == null || !ram.ramType().equals(mb.ramType())) return false;
        if (mb.formFactor() == null || !mb.formFactor().equals(computerCase.formFactor())) return false;
        if (gpu.lengthMm() > computerCase.lengthMm()) return false;

        int usedWatts = 0;
        for (Part part : parts) if (part.type() != PartType.PSU) usedWatts += part.watts();
        return psu.watts() * 10 >= usedWatts * 12; // Maitinimo bloko atsarga bent 20 %.
    }

    private double score(List<Part> parts, double[] weights) {
        double total = 0;
        for (Part part : parts) total += part.performance() * weights[part.type().ordinal()];
        return Math.round(total * 10.0) / 10.0; // 1 skaicius po kablelio.
    }

    // Svorio tvarka: CPU, MOTHERBOARD, RAM, GPU, STORAGE, PSU, CASE.
    // Kiekvienos paskirties svoriu suma = 1 (100 %).
    private double[] weights(String purpose) {
        return switch (purpose == null ? "" : purpose.toLowerCase()) {
            case "gaming" -> new double[]{0.30, 0, 0.10, 0.50, 0.10, 0, 0};
            case "office" -> new double[]{0.40, 0, 0.25, 0.05, 0.30, 0, 0};
            case "universal" -> new double[]{0.35, 0, 0.20, 0.25, 0.20, 0, 0};
            default -> throw new IllegalArgumentException("INVALID_PURPOSE: Pasirinkite gaming, office arba universal.");
        };
    }

    private static class Best {
        Build build; // Geriausias iki siol rastas variantas.
    }
}
