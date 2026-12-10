package app;
import com.fasterxml.jackson.databind.*;
import java.nio.file.*;
import java.util.*;
public class InMemoryGuideStore implements GuideStore {
    private final List<JsonNode> guides = new ArrayList<>();
    public InMemoryGuideStore(Path file) throws Exception { new ObjectMapper().readTree(file.toFile()).forEach(guides::add); }
    public List<JsonNode> all() { return guides; }
    public Optional<JsonNode> get(String id) { return guides.stream().filter(g -> id.equals(g.path("id").asText())).findFirst(); }
}
