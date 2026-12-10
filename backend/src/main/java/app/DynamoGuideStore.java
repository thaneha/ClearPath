package app;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

/** Each DynamoDB item: id (partition key), title, category, and json = the full guide document. */
public class DynamoGuideStore implements GuideStore {
    private static final ObjectMapper M = new ObjectMapper();
    private final DynamoDbClient db = DynamoDbClient.builder().httpClientBuilder(UrlConnectionHttpClient.builder()).build();
    private final String table;
    public DynamoGuideStore(String table) { this.table = table; }

    private JsonNode parse(Map<String, AttributeValue> item) {
        try { return M.readTree(item.get("json").s()); } catch (Exception e) { throw new IllegalStateException("Bad guide item"); }
    }
    public List<JsonNode> all() {
        List<JsonNode> out = new ArrayList<>();
        for (var page : db.scanPaginator(ScanRequest.builder().tableName(table).build())) page.items().forEach(i -> out.add(parse(i)));
        return out;
    }
    public Optional<JsonNode> get(String id) {
        var r = db.getItem(GetItemRequest.builder().tableName(table).key(Map.of("id", AttributeValue.fromS(id))).build());
        return r.hasItem() ? Optional.of(parse(r.item())) : Optional.empty();
    }
}
