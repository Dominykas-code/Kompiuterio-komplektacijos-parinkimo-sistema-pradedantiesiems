import java.util.ArrayList;
import java.util.List;

// Fiksuotas mokomasis katalogas pagal ankstesnio prototipo 2026-11-16 duomenis.
// Kainos - pavyzdines, ne gyvos parduotuviu kainos. Našumas - projektinis 0-100 balas.
public class DemoCatalog {
    private static Part p(String t, String id, String name, PartType type,
                          int price, int perf, String socket, String ram,
                          int watts, String form, int length) {
        return new Part(id, t, name, type, price, perf, socket, ram, watts, form, length);
    }

    public static List<Part> forTenant(String tenant) {
        List<Part> list = new ArrayList<>();
        if (tenant.equals("pcstart")) {
            list.add(p(tenant,"a-cpu-5500","AMD Ryzen 5 5500",PartType.CPU,107,70,"AM4",null,65,null,0));
            list.add(p(tenant,"a-cpu-5600","AMD Ryzen 5 5600",PartType.CPU,120,84,"AM4",null,65,null,0));
            list.add(p(tenant,"a-mb-a520","Gigabyte A520M DS3H V2",PartType.MOTHERBOARD,60,0,"AM4","DDR4",35,"mATX",0));
            list.add(p(tenant,"a-mb-b550","Gigabyte B550M DS3H R2",PartType.MOTHERBOARD,95,0,"AM4","DDR4",35,"mATX",0));
            list.add(p(tenant,"a-ram-team","TeamGroup Elite 16GB DDR4",PartType.RAM,127,70,null,"DDR4",8,null,0));
            list.add(p(tenant,"a-ram-kingston","Kingston FURY Beast 16GB DDR4",PartType.RAM,187,75,null,"DDR4",8,null,0));
            list.add(p(tenant,"a-gpu-entry","Palit GeForce RTX 3050 StormX 6GB",PartType.GPU,285,55,null,null,70,null,162));
            list.add(p(tenant,"a-gpu-mid","Gigabyte GeForce RTX 5060 WINDFORCE OC 8GB",PartType.GPU,429,88,null,null,145,null,199));
            list.add(p(tenant,"a-gpu-5050","MSI GeForce RTX 5050 GAMING OC 8GB",PartType.GPU,527,71,null,null,130,null,230));
            list.add(p(tenant,"a-ssd-500","Kingston NV3 500GB",PartType.STORAGE,95,60,null,null,5,null,0));
            list.add(p(tenant,"a-ssd-1000","Kingston NV3 1TB",PartType.STORAGE,130,78,null,null,5,null,0));
            list.add(p(tenant,"a-psu-550","Corsair CX550 550W",PartType.PSU,57,0,null,null,550,null,0));
            list.add(p(tenant,"a-case-matrexx","DeepCool MATREXX 40 3FS",PartType.CASE,42,0,null,null,0,"mATX",320));
        } else if (tenant.equals("buildlab")) {
            list.add(p(tenant,"b-cpu-basic","AMD Ryzen 5 5500",PartType.CPU,107,70,"AM4",null,65,null,0));
            list.add(p(tenant,"b-cpu-plus","AMD Ryzen 5 5600",PartType.CPU,120,84,"AM4",null,65,null,0));
            list.add(p(tenant,"b-mb","Gigabyte B550M DS3H R2",PartType.MOTHERBOARD,95,0,"AM4","DDR4",35,"mATX",0));
            list.add(p(tenant,"b-ram","Kingston FURY Beast 16GB DDR4",PartType.RAM,187,75,null,"DDR4",8,null,0));
            list.add(p(tenant,"b-gpu-basic","Palit GeForce RTX 3050 StormX 6GB",PartType.GPU,285,55,null,null,70,null,162));
            list.add(p(tenant,"b-gpu-fast","Gigabyte GeForce RTX 5060 WINDFORCE OC 8GB",PartType.GPU,429,88,null,null,145,null,199));
            list.add(p(tenant,"b-ssd","Kingston NV3 500GB",PartType.STORAGE,95,60,null,null,5,null,0));
            list.add(p(tenant,"b-psu","Corsair CX550 550W",PartType.PSU,57,0,null,null,550,null,0));
            list.add(p(tenant,"b-case","DeepCool MATREXX 40 3FS",PartType.CASE,42,0,null,null,0,"mATX",320));
        } else {
            throw new IllegalArgumentException("UNKNOWN_TENANT: Nezinoma organizacija.");
        }
        return List.copyOf(list);
    }
}
