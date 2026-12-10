import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.Desktop;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.io.IOException;

// Paprasta naršyklės sąsaja. Komponentų parinkimas atliekamas BuildPlanner,
// o kiekvienos organizacijos duomenys saugomi atskirai per BuildStore.
public class Main {
    private static final BuildPlanner planner = new BuildPlanner();
    private static final BuildStore store = new BuildStore(Path.of(System.getenv().getOrDefault("PCBUILDER_DATA", "data")));
    private static final int PORT = Integer.getInteger("pcbuilder.port", Integer.parseInt(System.getenv().getOrDefault("PCBUILDER_PORT", "8081")));

    public static void main(String[] args) throws Exception {
        // Du demonstraciniai klientai ir jų pradinės komplektacijos.
        store.seed("pcstart", "PCStart pavyzdys", planner.recommend("pcstart", 1000, "gaming", ""));
        store.seed("buildlab", "BuildLab pavyzdys", planner.recommend("buildlab", 1000, "gaming", ""));

        HttpServer server = HttpServer.create(new InetSocketAddress(System.getenv().getOrDefault("PCBUILDER_HOST", "127.0.0.1"), PORT), 0);
        server.createContext("/", Main::handle);
        server.start();
        System.out.println("PCBuilder paleistas: http://localhost:" + PORT);
        System.out.println("Norėdami sustabdyti programą, šiame lange paspauskite Ctrl+C.");

        // Paleidžiant Windows kompiuteryje automatiškai atidaro numatytąją naršyklę.
        if (!List.of(args).contains("--no-browser")) {
            try {
                if (Desktop.isDesktopSupported())
                    Desktop.getDesktop().browse(new URI("http://localhost:" + PORT));
                else
                    System.out.println("Atidarykite http://localhost:" + PORT);
            } catch (Throwable ignored) {
                System.out.println("Naršyklę atidarykite rankiniu būdu: http://localhost:" + PORT);
            }
        }
    }

    private static void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            if (path.equals("/style.css") && method.equals("GET")) { css(ex); return; }
            if (path.equals("/favicon.ico")) { send(ex, 204, "text/plain", ""); return; }
            if (path.equals("/login") && method.equals("POST")) { login(ex); return; }

            Auth.User user = user(ex);
            String tenant = user == null ? null : user.tenant();
            if (path.startsWith("/api/")) { api(ex, path, method, user); return; }
            if (tenant == null) {
                if (method.equals("GET")) { page(ex, 200, "Prisijungimas", null, loginForm("")); return; }
                redirect(ex, "/"); return;
            }
            if (path.equals("/logout") && method.equals("POST")) { logout(ex); return; }
            if (method.equals("POST") && !user.admin()) {
                page(ex, 403, "Prieiga draudžiama", tenant, message("VIEWER rolė gali tik peržiūrėti duomenis.", true)); return;
            }
            if (path.equals("/settings") && method.equals("GET")) { page(ex, 200, "Nustatymai", tenant, settingsPage(tenant, user.admin())); return; }
            if (path.equals("/settings") && method.equals("POST")) { updateSettings(ex, tenant); redirect(ex, "/settings"); return; }
            if (path.equals("/") && method.equals("GET")) { page(ex, 200, "Parinkti kompiuterį", tenant, dashboard(tenant, "")); return; }
            if (path.equals("/create") && method.equals("POST")) { create(ex, tenant); return; }
            if (path.equals("/my") && method.equals("GET")) { page(ex, 200, "Mano komplektacijos", tenant, myBuilds(tenant)); return; }
            if (path.equals("/build") && method.equals("GET")) { showBuild(ex, tenant); return; }
            if (path.equals("/rename") && method.equals("POST")) { rename(ex, tenant); return; }
            if (path.equals("/isolation") && method.equals("POST")) { isolation(ex, tenant); return; }
            page(ex, 404, "Nerasta", tenant, message("Puslapis nerastas.", true));
        } catch (IllegalArgumentException exBad) {
            if (path.startsWith("/api/")) { send(ex, 422, "text/plain; charset=UTF-8", exBad.getMessage()); return; }
            String tenant = tenant(ex);
            String error = exBad.getMessage() == null ? "Neteisingi duomenys." : exBad.getMessage();
            String content = tenant == null ? loginForm(error) : dashboard(tenant, error);
            page(ex, 422, "Įvesties klaida", tenant, content);
        } catch (Exception unexpected) {
            unexpected.printStackTrace();
            page(ex, 500, "Serverio klaida", tenant(ex), message("Įvyko vidinė serverio klaida.", true));
        } finally { ex.close(); }
    }

    private static void login(HttpExchange ex) throws IOException {
        String key = form(ex).getOrDefault("key", "").trim();
        Auth.User user = Auth.authenticate(key);
        if (user == null) { page(ex, 401, "Neteisingas raktas", null, loginForm("Neteisingas demonstracinės organizacijos raktas.")); return; }
        ex.getResponseHeaders().add("Set-Cookie", "PCSESSION=" + Auth.token(user) + "; Path=/; Max-Age=3600; HttpOnly; SameSite=Lax");
        redirect(ex, "/");
    }

    private static void logout(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().add("Set-Cookie", "PCSESSION=; Max-Age=0; Path=/; HttpOnly; SameSite=Lax");
        redirect(ex, "/");
    }

    private static Auth.User user(HttpExchange ex) {
        String header = ex.getRequestHeaders().getFirst("Authorization");
        if (header != null) return header.startsWith("Bearer ") ? Auth.authenticate(header.substring(7)) : null;
        return Auth.verify(cookie(ex, "PCSESSION"));
    }

    private static String tenant(HttpExchange ex) {
        Auth.User user = user(ex);
        return user == null ? null : user.tenant();
    }

    private static String cookie(HttpExchange ex, String name) {
        String header = ex.getRequestHeaders().getFirst("Cookie");
        if (header == null) return null;
        for (String part : header.split(";")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length == 2 && pair[0].equals(name)) return pair[1];
        }
        return null;
    }

    private static BuildStore.SavedBuild createBuild(String tenant, Map<String, String> input) {
        int budget;
        try { budget = Integer.parseInt(input.getOrDefault("budget", "").trim()); }
        catch (NumberFormatException err) { throw new IllegalArgumentException("Biudžetas turi būti sveikasis skaičius."); }
        String purpose = input.getOrDefault("purpose", "gaming");
        String preferred = input.getOrDefault("preferred", "");
        Build build = planner.recommend(tenant, budget, purpose, preferred, store.settings(tenant));
        return store.save(tenant, "Komplektacija " + budget + " €", build);
    }

    private static void create(HttpExchange ex, String tenant) throws IOException {
        BuildStore.SavedBuild saved = createBuild(tenant, form(ex));
        redirect(ex, "/build?id=" + enc(saved.id()));
    }

    private static void updateSettings(HttpExchange ex, String tenant) throws IOException {
        int limit = Integer.parseInt(form(ex).getOrDefault("maxBudget", ""));
        store.setSettings(tenant, new TenantSettings(limit));
    }

    private static String settingsPage(String tenant, boolean admin) {
        int limit = store.settings(tenant).maxBudget();
        return "<h1>Organizacijos nustatymai</h1><section class='panel'><p>Didžiausias leidžiamas komplektacijos biudžetas: <b>" + limit + " €</b></p>"
                + (admin ? "<form action='/settings' method='post'><label>Biudžeto limitas<input name='maxBudget' type='number' min='1' max='10000' value='" + limit + "' required></label><button class='primary'>Išsaugoti</button></form>" : "<p>VIEWER rolė negali keisti nustatymų.</p>") + "</section>";
    }

    // API priima raktą arba pasirašytą slapuką kiekvienoje užklausoje.
    private static void api(HttpExchange ex, String path, String method, Auth.User user) throws IOException {
        String type = "text/plain; charset=UTF-8";
        if (user == null) { send(ex, 401, type, "UNAUTHORIZED"); return; }
        String tenant = user.tenant();
        if (method.equals("POST") && !user.admin()) { send(ex, 403, type, "FORBIDDEN"); return; }
        if (path.equals("/api/recommend") && method.equals("POST")) {
            send(ex, 201, type, buildText(createBuild(tenant, form(ex)))); return;
        }
        if (path.equals("/api/build") && method.equals("GET")) {
            BuildStore.SavedBuild item = store.find(tenant, params(ex.getRequestURI().getRawQuery()).getOrDefault("id", ""));
            if (item == null) send(ex, 404, type, "NOT_FOUND");
            else send(ex, 200, type, buildText(item));
            return;
        }
        if (path.equals("/api/rename") && method.equals("POST")) {
            Map<String, String> input = form(ex);
            String label = input.getOrDefault("label", "").trim();
            if (label.isBlank() || label.length() > 70) throw new IllegalArgumentException("Pavadinimas: 1–70 simbolių.");
            boolean ok = store.rename(tenant, input.getOrDefault("id", ""), label);
            send(ex, ok ? 200 : 404, type, ok ? "RENAMED" : "NOT_FOUND"); return;
        }
        if (path.equals("/api/settings") && method.equals("GET")) {
            send(ex, 200, type, "maxBudget=" + store.settings(tenant).maxBudget()); return;
        }
        if (path.equals("/api/settings") && method.equals("POST")) {
            updateSettings(ex, tenant); send(ex, 200, type, "maxBudget=" + store.settings(tenant).maxBudget()); return;
        }
        send(ex, 404, type, "NOT_FOUND");
    }

    private static String buildText(BuildStore.SavedBuild item) {
        return "id=" + item.id() + "\nlabel=" + item.label() + "\nprice=" + item.build().totalEur()
                + "\nscore=" + item.build().score() + "\nnote=" + item.build().note() + "\nparts=" + item.build().parts().size();
    }

    private static void showBuild(HttpExchange ex, String tenant) throws IOException {
        String id = params(ex.getRequestURI().getRawQuery()).getOrDefault("id", "");
        BuildStore.SavedBuild item = store.find(tenant, id); // Svarbu: čia užtikrinama organizacijų izoliacija.
        if (item == null) { page(ex, 404, "Komplektacija nerasta", tenant, message("Komplektacija nerasta arba priklauso kitai organizacijai.", true)); return; }
        StringBuilder rows = new StringBuilder();
        for (Part p : item.build().parts()) rows.append("<div class='part'><span class='part-icon'>")
                .append(icon(p.type())).append("</span><div class='part-copy'><b>")
                .append(h(label(p.type()))).append("</b><span>").append(h(p.name()))
                .append("</span></div><strong>").append(p.priceEur()).append(" €</strong></div>");
        boolean conflict = item.build().note().startsWith("KONFLIKTAS");
        String content = "<div class='back'><a href='/'>← Nauja komplektacija</a> <a href='/my'>Mano komplektacijos</a></div>"
                + "<div class='eyebrow'>PARINKIMO REZULTATAS · " + h(item.id()) + "</div>"
                + "<h1>Jūsų kompiuterio komplektacija</h1><p class='subtitle'>Visos 7 dalys parinktos pagal biudžetą ir patikrintas suderinamumas.</p>"
                + "<section class='result-stats'><div><small>Bendra kaina</small><strong>" + item.build().totalEur() + " €</strong></div>"
                + "<div><small>Našumo įvertis</small><strong>" + String.format(java.util.Locale.US, "%.1f", item.build().score()) + "<em>/100</em></strong></div>"
                + "<div><small>Suderinamumas</small><strong class='good'>✓ Tinka</strong></div></section>"
                + "<section class='panel'><h2>Parinkti komponentai</h2>" + rows + "</section>"
                + "<div class='notice " + (conflict ? "warn" : "success") + "'><b>" + (conflict ? "Alternatyva pagal biudžetą" : "Parinkimas atliktas") + "</b><p>"
                + h(item.build().note()) + "</p></div>";
        page(ex, 200, "Rezultatas", tenant, content);
    }

    private static void rename(HttpExchange ex, String tenant) throws IOException {
        Map<String, String> input = form(ex);
        String id = input.getOrDefault("id", "");
        String label = input.getOrDefault("label", "").trim();
        if (label.isBlank() || label.length() > 70) throw new IllegalArgumentException("Pavadinimas: 1–70 simbolių.");
        if (!store.rename(tenant, id, label)) {
            page(ex, 404, "Prieiga negalima", tenant, message("Įrašo nėra arba jis priklauso kitai organizacijai. Keitimas užblokuotas.", true));
            return;
        }
        redirect(ex, "/my");
    }

    private static void isolation(HttpExchange ex, String tenant) throws IOException {
        String foreignId = tenant.equals("pcstart") ? "buildlab-001" : "pcstart-001";
        boolean readBlocked = store.find(tenant, foreignId) == null;
        boolean editBlocked = !store.rename(tenant, foreignId, "Negalimas pervadinimas");
        String content = "<div class='eyebrow'>III ETAPO REIKALAVIMAS</div><h1>Organizacijų duomenų atskyrimas</h1>"
                + "<p class='subtitle'>Tikriname, ar <b>" + h(tenant) + "</b> gali pasiekti kitai organizacijai priklausantį įrašą <code>" + h(foreignId) + "</code>.</p>"
                + "<div class='check-card'><span>Bandymas perskaityti svetimą įrašą</span><strong>" + (readBlocked ? "✓ Užblokuota" : "✕ Nepavyko") + "</strong></div>"
                + "<div class='check-card'><span>Bandymas pakeisti svetimą įrašą</span><strong>" + (editBlocked ? "✓ Užblokuota" : "✕ Nepavyko") + "</strong></div>"
                + "<div class='notice success'><b>Duomenų izoliacija tikrinama Java kode.</b><p><code>BuildStore.find()</code> ir <code>BuildStore.rename()</code> tikrina organizacijos ID, todėl vien sąsajos slėpimu nepasikliaujama.</p></div>";
        page(ex, 200, "Izoliacijos patikra", tenant, content);
    }

    private static String loginForm(String error) {
        return "<div class='login-wrap'><div class='eyebrow'>PCBUILDER · III ETAPAS</div>"
                + "<h1>Kompiuterio komplektacija be spėliojimų</h1><p class='subtitle'>Įveskite organizacijos demonstracinį raktą (žr. README).</p>"
                + (error.isBlank() ? "" : message(error, true))
                + "<section class='panel'><form action='/login' method='post' class='build-form'><label>Prisijungimo raktas<input type='password' name='key' required></label><button class='primary'>Prisijungti</button></form></section></div>";
    }

    private static String dashboard(String tenant, String error) {
        StringBuilder options = new StringBuilder("<option value=''>Nesvarbu – parinkti automatiškai</option>");
        for (Part p : DemoCatalog.forTenant(tenant)) options.append("<option value='").append(h(p.id())).append("'>")
                .append(h(label(p.type()))).append(" · ").append(h(p.name())).append(" (" + p.priceEur() + " €)</option>");
        return "<div class='eyebrow'>SUMANUS PARINKIMAS</div><h1>Susikurkite tinkamą kompiuterį</h1>"
                + "<p class='subtitle'>Nurodykite biudžetą ir paskirtį. Java algoritmas parinks geriausią suderinamą derinį iš katalogo.</p>"
                + (error.isBlank() ? "" : message(error, true))
                + "<p>Organizacijos biudžeto limitas: <b>" + store.settings(tenant).maxBudget() + " €</b>. Nustačius mažesnę ribą, ji taikoma parinkimui.</p>"
                + "<div class='two-cols'><section class='panel'><div class='section-head'><span class='step'>01</span><h2>Jūsų poreikiai</h2></div>"
                + "<form method='post' action='/create' class='build-form'>"
                + "<label>Biudžetas (EUR)<input type='number' name='budget' min='1' step='1' value='1000' required></label>"
                + "<label>Kam naudosite kompiuterį?<select name='purpose'><option value='gaming'>Žaidimams</option><option value='office'>Darbui / biurui</option><option value='universal'>Universaliai</option></select></label>"
                + "<label>Pageidaujamas komponentas <small>(nebūtina)</small><select name='preferred'>" + options + "</select></label>"
                + "<button class='primary large' type='submit'>Parinkti komplektaciją →</button>"
                + "</form></section>"
                + "<aside class='side-stack'><section class='panel tinted'><span class='small-tag'>GREITAS PAVYZDYS</span><h2>1000 € žaidimams</h2>"
                + "<p>Pagrindiniame PCStart kataloge su numatytuoju limitu parenkama 965 € komplektacija, kurios įvertis 84,0/100.</p><div class='example-price'>965 € <span>· 84,0 / 100</span></div></section>"
                + "<section class='panel'><span class='small-tag'>KĄ TIKRINA SISTEMA?</span><div class='checks'>"
                + "<span>✓ CPU ir plokštės lizdas</span><span>✓ RAM tipas</span><span>✓ Korpuso dydis</span><span>✓ GPU ilgis</span><span>✓ PSU galios atsarga</span><span>✓ Biudžeto limitas</span>"
                + "</div></section></aside></div>"
                + "<div class='demo-tips'><b>Gynimo pavyzdžiai:</b> 200 € → klaida; PCStart 1000 € + pageidaujama RTX 5050 → alternatyva RTX 5060.</div>";
    }

    private static String myBuilds(String tenant) {
        List<BuildStore.SavedBuild> mine = store.list(tenant);
        StringBuilder content = new StringBuilder("<div class='eyebrow'>TIK JŪSŲ ORGANIZACIJOS DUOMENYS</div><h1>Mano komplektacijos</h1><p class='subtitle'>Čia rodomi tik „" + h(tenant) + "“ organizacijos įrašai.</p><section class='panel'>");
        for (BuildStore.SavedBuild item : mine) {
            content.append("<div class='saved'><div><a href='/build?id=").append(enc(item.id())).append("'><b>")
                    .append(h(item.label())).append("</b></a><span class='muted'>ID: ").append(h(item.id()))
                    .append(" · ").append(item.build().totalEur()).append(" € · ")
                    .append(item.build().score()).append("/100</span></div><form action='/rename' method='post' class='rename'>")
                    .append("<input type='hidden' name='id' value='").append(h(item.id()))
                    .append("'><input type='text' name='label' maxlength='70' required placeholder='Naujas pavadinimas' aria-label='Naujas pavadinimas'>")
                    .append("<button type='submit'>Pervadinti</button></form></div>");
        }
        return content.append("</section><div class='back'><a href='/'>← Parinkti naują komplektaciją</a></div>").toString();
    }

    private static void page(HttpExchange ex, int code, String title, String tenant, String body) throws IOException {
        Auth.User current = user(ex);
        String navigation = tenant == null ? "" :
                "<nav><a href='/'>Parinkimas</a><a href='/my'>Mano komplektacijos</a>"
                + "<a href='/settings'>Nustatymai</a>"
                + (current != null && current.admin() ? "<form method='post' action='/isolation'><button>Patikrinti izoliaciją</button></form>" : "")
                + "<span class='tenant'>● " + h(tenant.equals("pcstart") ? "PCStart" : "BuildLab") + " · " + (current == null ? "" : h(current.role())) + "</span>"
                + "<form method='post' action='/logout'><button class='logout'>Atsijungti</button></form></nav>";
        String html = "<!doctype html><html lang='lt'><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1'>"
                + "<title>" + h(title) + " – PCBuilder</title><link rel='stylesheet' href='/style.css'></head><body>"
                + "<header class='topbar'><div class='top-inner'><a class='brand' href='/'><span class='brand-icon'>⌘</span> PCBuilder<span class='brand-dot'>.</span></a>"
                + navigation + "</div></header><main class='container'>" + (current != null && !current.admin() ? "<p class='notice'>VIEWER: tik peržiūra. Kūrimas, redagavimas ir nustatymų keitimas draudžiami.</p>" : "") + body + "</main>"
                + "</body></html>";
        send(ex, code, "text/html; charset=UTF-8", html);
    }

    private static String message(String text, boolean error) {
        return "<div class='notice " + (error ? "error" : "success") + "'><b>" + (error ? "Pranešimas" : "Atlikta") + "</b><p>" + h(text) + "</p></div>";
    }

    private static String icon(PartType type) {
        return switch (type) {
            case CPU -> "◉"; case MOTHERBOARD -> "▦"; case RAM -> "▥";
            case GPU -> "▣"; case STORAGE -> "◈"; case PSU -> "⚡"; case CASE -> "▤";
        };
    }
    private static String label(PartType type) {
        return switch (type) {
            case CPU -> "Procesorius"; case MOTHERBOARD -> "Pagrindinė plokštė";
            case RAM -> "RAM atmintis"; case GPU -> "Vaizdo plokštė";
            case STORAGE -> "SSD kaupiklis"; case PSU -> "Maitinimo blokas";
            case CASE -> "Korpusas";
        };
    }
    private static Map<String, String> form(HttpExchange ex) throws IOException {
        return params(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
    }
    private static Map<String, String> params(String text) {
        Map<String, String> result = new HashMap<>();
        if (text == null || text.isBlank()) return result;
        for (String item : text.split("&")) {
            String[] kv = item.split("=", 2);
            String k = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String v = kv.length == 2 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            result.put(k, v);
        }
        return result;
    }
    private static String enc(String text) { return URLEncoder.encode(text, StandardCharsets.UTF_8); }
    private static String h(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
    private static void redirect(HttpExchange ex, String url) throws IOException {
        ex.getResponseHeaders().set("Location", url);
        ex.sendResponseHeaders(303, -1);
    }
    private static void css(HttpExchange ex) throws IOException {
        Path path = Path.of("web", "style.css");
        if (!Files.exists(path)) { send(ex, 404, "text/plain", "CSS failas nerastas"); return; }
        byte[] bytes = Files.readAllBytes(path);
        ex.getResponseHeaders().set("Content-Type", "text/css; charset=UTF-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(200, bytes.length);
        ex.getResponseBody().write(bytes);
    }
    private static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(code, code == 204 ? -1 : bytes.length);
        if (code != 204) ex.getResponseBody().write(bytes);
    }
}
