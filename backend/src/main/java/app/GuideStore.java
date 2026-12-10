package app;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
public interface GuideStore {
    List<JsonNode> all();
    Optional<JsonNode> get(String id);
}
