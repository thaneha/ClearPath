package app;
import com.amazonaws.services.lambda.runtime.*;
import com.amazonaws.services.lambda.runtime.events.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import java.util.regex.*;

/** Read-only guides API: GET /guides, /guides/{id}, /search?q= */
public class Handler implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {
    static final ObjectMapper M = new ObjectMapper();
    /** Aadhaar (12 digits), PAN, long digit runs (phone / account numbers), e-mail. */
    static final List<Pattern> PII = List.of(
        Pattern.compile("\\b\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}\\b"), Pattern.compile("\\b[A-Za-z]{5}\\d{4}[A-Za-z]\\b"),
        Pattern.compile("\\b\\d{9,18}\\b"), Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+"));
    /** Only these hosts may appear in official_links (enforced by tests). */
    public static final Set<String> ALLOWED_LINK_DOMAINS = Set.of("incometax.gov.in", "uidai.gov.in", "myaadhaar.uidai.gov.in",
        "pmjdy.gov.in", "rbi.org.in", "onlineservices.nsdl.com", "pan.utiitsl.com", "digilocker.gov.in",
        "passportindia.gov.in", "voters.eci.gov.in", "unifiedportal-mem.epfindia.gov.in", "epfindia.gov.in", "cybercrime.gov.in");

    private final GuideStore store; private final String origin;
    public Handler() { this(new DynamoGuideStore(System.getenv("TABLE_NAME")), Optional.ofNullable(System.getenv("ALLOWED_ORIGIN")).orElse("*")); }
    Handler(GuideStore store, String origin) { this.store = store; this.origin = origin; }

    static boolean containsPii(String s) { return PII.stream().anyMatch(p -> p.matcher(s).find()); }

    APIGatewayV2HTTPResponse respond(int status, Object body) {
        try {
            return APIGatewayV2HTTPResponse.builder().withStatusCode(status).withBody(M.writeValueAsString(body)).withHeaders(Map.of(
                "Content-Type", "application/json; charset=utf-8", "Access-Control-Allow-Origin", origin,
                "X-Content-Type-Options", "nosniff", "Cache-Control", status == 200 ? "public, max-age=300" : "no-store")).build();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    static Map<String, String> error(String m) { return Map.of("error", m); }

    static ObjectNode brief(JsonNode g) {
        ObjectNode o = M.createObjectNode();
        for (String k : List.of("id", "title", "category", "summary", "tags", "last_verified")) o.set(k, g.has(k) ? g.get(k) : NullNode.instance);
        return o;
    }
    static String text(JsonNode n) { return n == null ? "" : n.toString().toLowerCase(); }

    static int score(JsonNode g, List<String> tokens) {
        String[] f = {text(g.get("title")), text(g.get("tags")), text(g.get("summary")), text(g.get("steps")), text(g.get("problems")), text(g.get("documents"))};
        int[] w = {5, 3, 2, 1, 1, 1}; int total = 0;
        for (String t : tokens) {
            int hit = 0;
            for (int i = 0; i < f.length; i++) if (f[i].contains(t)) hit += w[i];
            if (hit == 0) return 0;               // every word must match somewhere
            total += hit;
        }
        return total;
    }
    List<JsonNode> search(String q) {
        List<String> tokens = new ArrayList<>();
        Matcher m = Pattern.compile("[a-z0-9]{2,}").matcher(q.toLowerCase());
        while (m.find() && tokens.size() < 8) tokens.add(m.group());
        if (tokens.isEmpty()) return List.of();
        return store.all().stream().filter(g -> score(g, tokens) > 0)
            .sorted(Comparator.comparingInt((JsonNode g) -> score(g, tokens)).reversed()).<JsonNode>map(Handler::brief).toList();
    }

    @Override public APIGatewayV2HTTPResponse handleRequest(APIGatewayV2HTTPEvent ev, Context ctx) {
        String method = ev.getRequestContext().getHttp().getMethod(), path = ev.getRawPath();
        Map<String, String> qs = Optional.ofNullable(ev.getQueryStringParameters()).orElse(Map.of());
        if (method.equals("OPTIONS")) return respond(204, Map.of());
        if (!method.equals("GET")) return respond(405, error("Method not allowed"));
        try {
            if (path.equals("/guides")) {
                String cat = qs.get("category");
                var list = store.all().stream().filter(g -> cat == null || cat.equals(g.path("category").asText()))
                    .sorted(Comparator.comparing((JsonNode g) -> g.path("title").asText())).<JsonNode>map(Handler::brief).toList();
                return respond(200, Map.of("guides", list));
            }
            if (path.startsWith("/guides/")) {
                String id = path.substring(8); if (id.length() > 64) id = id.substring(0, 64);
                var g = store.get(id);
                return g.isPresent() ? respond(200, g.get()) : respond(404, error("Guide not found"));
            }
            if (path.equals("/search")) {
                String q = qs.getOrDefault("q", ""); if (q.length() > 100) q = q.substring(0, 100);
                if (containsPii(q)) return respond(400, error("Please don't type personal numbers (Aadhaar, PAN, account, phone) or e-mail here. Search with plain words, e.g. 'PAN correction'."));
                return respond(200, Map.of("results", search(q)));
            }
            return respond(404, error("Not found"));
        } catch (Exception e) {
            ctx_log(e); return respond(500, error("Something went wrong. Please try again."));
        }
    }
    private static void ctx_log(Exception e) { System.err.println("ERROR " + e.getClass().getSimpleName()); } // never log request data
}
