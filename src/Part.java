// Vienas katalogo komponentas. Record automatiskai turi konstruktoriu ir getterius (pvz., priceEur()).
public record Part(
    String id, String tenantId, String name, PartType type,
    int priceEur, int performance, String socket, String ramType,
    int watts, String formFactor, int lengthMm
) implements java.io.Serializable { }
// watts: PSU - tiekiama galia, kitiems komponentams - sunaudojama galia.
// lengthMm: GPU - ilgis, CASE - didziausias leidziamas GPU ilgis.
