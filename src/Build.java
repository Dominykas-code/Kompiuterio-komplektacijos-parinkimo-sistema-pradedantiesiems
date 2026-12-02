import java.util.List;

// Sukurtos komplektacijos rezultatas.
public record Build(List<Part> parts, int totalEur, double score, String note) {
    public Build {
        parts = List.copyOf(parts); // Kad po parinkimo detaliu sarasas nepasikeistu.
    }
}
