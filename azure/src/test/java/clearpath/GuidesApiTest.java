package clearpath;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class GuidesApiTest {
    static final Path DATA = Path.of("..", "data", "guides.json");
    GuidesApi api; JsonNode guides;
    @BeforeEach void setUp() throws Exception {
        guides = new ObjectMapper().readTree(DATA.toFile());
        List<JsonNode> list = new ArrayList<>(); guides.forEach(list::add);
        api = new GuidesApi(new GuideStore() {
            public List<JsonNode> all() { return list; }
            public Optional<JsonNode> get(String id) { return list.stream().filter(g -> id.equals(g.path("id").asText())).findFirst(); } });
    }
    GuidesApi.Result get(String p, String... kv) { Map<String, String> q = new HashMap<>(); for (int i = 0; i < kv.length; i += 2) q.put(kv[i], kv[i + 1]); return api.handle("GET", p, q); }
    @Test void list() throws Exception { var r = get("/guides"); assertEquals(200, r.status()); assertEquals(guides.size(), GuidesApi.M.readTree(r.body()).get("guides").size()); }
    @Test void oneAndMissing() { assertEquals(200, get("/guides/pan-apply").status()); assertEquals(404, get("/guides/nope").status()); }
    @Test void searchRanks() throws Exception { assertEquals("aadhaar-enrol", GuidesApi.M.readTree(get("/search", "q", "aadhaar enrolment").body()).get("results").get(0).get("id").asText()); }
    @Test void piiRejected() { for (String q : List.of("1234 5678 9012", "ABCDE1234F", "9876543210", "me@mail.com")) assertEquals(400, get("/search", "q", q).status(), q); }
    @Test void postBlocked() { assertEquals(405, api.handle("POST", "/guides", Map.of()).status()); }
    @Test void linksAllowedAndCovered() {
        for (JsonNode g : guides) {
            Set<String> covered = new HashSet<>(); g.get("sample_forms").forEach(sf -> sf.get("links").forEach(l -> covered.add(l.asText())));
            for (JsonNode l : g.get("official_links")) { String url = l.get("url").asText(); URI u = URI.create(url);
                assertEquals("https", u.getScheme()); assertTrue(GuidesApi.ALLOWED_LINK_DOMAINS.contains(u.getHost().replaceFirst("^www\\.", "")), url);
                assertTrue(covered.contains(url), g.get("id") + " has no sample form for " + url); }
        }
    }
}
