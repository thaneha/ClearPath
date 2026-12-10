package clearpath;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import java.util.regex.*;

/** Platform-independent API logic: GET /guides, /guides/{id}, /search?q= */
public class GuidesApi {
    public record Result(int status, String body) {}
    static final ObjectMapper M = new ObjectMapper();
    static final List<Pattern> PII = List.of(Pattern.compile("\\b\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}\\b"), Pattern.compile("\\b[A-Za-z]{5}\\d{4}[A-Za-z]\\b"),
        Pattern.compile("\\b\\d{9,18}\\b"), Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+"));
    public static final Set<String> ALLOWED_LINK_DOMAINS = Set.of("incometax.gov.in", "uidai.gov.in", "myaadhaar.uidai.gov.in", "pmjdy.gov.in",
        "rbi.org.in", "onlineservices.nsdl.com", "pan.utiitsl.com", "digilocker.gov.in", "passportindia.gov.in", "voters.eci.gov.in",
        "unifiedportal-mem.epfindia.gov.in", "epfindia.gov.in", "cybercrime.gov.in");
    private final GuideStore store;
    public GuidesApi(GuideStore store) { this.store = store; }

    static boolean containsPii(String s) { return PII.stream().anyMatch(p -> p.matcher(s).find()); }
    static Result ok(Object o) { return json(200, o); }
    static Result json(int status, Object o) { try { return new Result(status, M.writeValueAsString(o)); } catch (Exception e) { throw new IllegalStateException(e); } }
    static Result err(int status, String m) { return json(status, Map.of("error", m)); }
    static ObjectNode brief(JsonNode g) {
        ObjectNode o = M.createObjectNode();
        for (String k : List.of("id", "title", "category", "summary", "tags", "last_verified")) o.set(k, g.has(k) ? g.get(k) : NullNode.instance);
        return o;
    }
    static String text(JsonNode n) { return n == null ? "" : n.toString().toLowerCase(); }
    static int score(JsonNode g, List<String> tokens) {
        String[] f = {text(g.get("title")), text(g.get("tags")), text(g.get("summary")), text(g.get("steps")), text(g.get("problems")), text(g.get("documents")), text(g.get("overview"))};
        int[] w = {5, 3, 2, 1, 1, 1, 1}; int total = 0;
        for (String t : tokens) { int hit = 0; for (int i = 0; i < f.length; i++) if (f[i].contains(t)) hit += w[i]; if (hit == 0) return 0; total += hit; }
        return total;
    }
    List<JsonNode> search(String q) {
        List<String> tokens = new ArrayList<>(); Matcher m = Pattern.compile("[a-z0-9]{2,}").matcher(q.toLowerCase());
        while (m.find() && tokens.size() < 8) tokens.add(m.group());
        if (tokens.isEmpty()) return List.of();
        return store.all().stream().filter(g -> score(g, tokens) > 0)
            .sorted(Comparator.comparingInt((JsonNode g) -> score(g, tokens)).reversed()).<JsonNode>map(GuidesApi::brief).toList();
    }
    public Result handle(String method, String path, Map<String, String> qs) {
        if (method.equals("OPTIONS")) return new Result(204, "");
        if (!method.equals("GET")) return err(405, "Method not allowed");
        try {
            if (path.equals("/guides")) {
                String cat = qs.get("category");
                return ok(Map.of("guides", store.all().stream().filter(g -> cat == null || cat.equals(g.path("category").asText()))
                    .sorted(Comparator.comparing((JsonNode g) -> g.path("title").asText())).<JsonNode>map(GuidesApi::brief).toList()));
            }
            if (path.startsWith("/guides/")) {
                String id = path.substring(8); if (id.length() > 64) id = id.substring(0, 64);
                var g = store.get(id); return g.isPresent() ? ok(g.get()) : err(404, "Guide not found");
            }
            if (path.equals("/search")) {
                String q = qs.getOrDefault("q", ""); if (q.length() > 100) q = q.substring(0, 100);
                if (containsPii(q)) return err(400, "Please don't type personal numbers (Aadhaar, PAN, account, phone) or e-mail here. Search with plain words, e.g. 'PAN correction'.");
                return ok(Map.of("results", search(q)));
            }
            return err(404, "Not found");
        } catch (Exception e) { System.err.println("ERROR " + e.getClass().getSimpleName()); return err(500, "Something went wrong. Please try again."); }
    }
}
