package app;
import com.amazonaws.services.lambda.runtime.events.*;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class HandlerTest {
    static final Path DATA = Path.of("..", "data", "guides.json");   // Maven runs in backend/
    Handler h; JsonNode guides;

    @BeforeEach void setUp() throws Exception { h = new Handler(new InMemoryGuideStore(DATA), "*"); guides = new ObjectMapper().readTree(DATA.toFile()); }

    APIGatewayV2HTTPResponse call(String method, String path, String... kv) {
        Map<String, String> qs = new HashMap<>(); for (int i = 0; i < kv.length; i += 2) qs.put(kv[i], kv[i + 1]);
        var ctx = APIGatewayV2HTTPEvent.RequestContext.builder().withHttp(APIGatewayV2HTTPEvent.RequestContext.Http.builder().withMethod(method).build()).build();
        return h.handleRequest(APIGatewayV2HTTPEvent.builder().withRawPath(path).withQueryStringParameters(qs).withRequestContext(ctx).build(), null);
    }
    JsonNode body(APIGatewayV2HTTPResponse r) throws Exception { return Handler.M.readTree(r.getBody()); }

    @Test void listsGuides() throws Exception { var r = call("GET", "/guides"); assertEquals(200, r.getStatusCode()); assertEquals(guides.size(), body(r).get("guides").size()); }
    @Test void getAndNotFound() { assertEquals(200, call("GET", "/guides/pan-apply").getStatusCode()); assertEquals(404, call("GET", "/guides/nope").getStatusCode()); }
    @Test void searchRanksRelevant() throws Exception { assertEquals("aadhaar-enrol", body(call("GET", "/search", "q", "aadhaar enrolment")).get("results").get(0).get("id").asText()); }
    @Test void allWordsMustMatch() throws Exception { assertEquals(0, body(call("GET", "/search", "q", "pan zzzzqq")).get("results").size()); }
    @Test void piiRejected() { for (String q : List.of("1234 5678 9012", "ABCDE1234F", "9876543210", "me@mail.com")) assertEquals(400, call("GET", "/search", "q", q).getStatusCode(), q); }
    @Test void postBlocked() { assertEquals(405, call("POST", "/guides").getStatusCode()); }
    @Test void schemaAndOfficialLinks() {
        for (JsonNode g : guides) {
            for (String k : List.of("id", "title", "category", "summary", "steps", "documents", "form_tips", "problems", "official_links", "overview", "sample_forms"))
                assertTrue(g.hasNonNull(k) && g.get(k).size() + g.get(k).asText().length() > 0, g.get("id") + " missing " + k);
            for (JsonNode l : g.get("official_links")) { URI u = URI.create(l.get("url").asText());
                assertEquals("https", u.getScheme()); assertTrue(Handler.ALLOWED_LINK_DOMAINS.contains(u.getHost().replaceFirst("^www\\.", "")), u.toString()); }
        }
    }

    @Test void everyOfficialLinkHasASampleForm() {
        for (JsonNode g : guides) {
            Set<String> covered = new HashSet<>();
            for (JsonNode sf : g.get("sample_forms")) sf.get("links").forEach(l -> covered.add(l.asText()));
            for (JsonNode l : g.get("official_links")) assertTrue(covered.contains(l.get("url").asText()), g.get("id") + " " + l.get("url"));
        }
    }
}
