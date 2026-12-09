// komponentai part
public record Part(
    String id, String tenantId, String name, PartType type,
    int priceEur, int performance, String socket, String ramType,
    int watts, String formFactor, int lengthMm
) { }

