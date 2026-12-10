package clearpath;
import com.azure.data.tables.*;
import com.azure.data.tables.models.*;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import java.util.regex.Pattern;

/** Azure Table Storage: PartitionKey "guide", RowKey = guide id, property "json" = whole guide (max ~32K characters). */
public class TableGuideStore implements GuideStore {
    static final String TABLE = "guides", PK = "guide";
    private static final ObjectMapper M = new ObjectMapper();
    private final TableClient t;
    public TableGuideStore(String connectionString) { t = new TableClientBuilder().connectionString(connectionString).tableName(TABLE).buildClient(); }
    private JsonNode parse(TableEntity e) {
        try { return M.readTree((String) e.getProperty("json")); } catch (Exception x) { throw new IllegalStateException("Bad guide row"); }
    }
    public List<JsonNode> all() { List<JsonNode> out = new ArrayList<>(); for (TableEntity e : t.listEntities()) out.add(parse(e)); return out; }
    public Optional<JsonNode> get(String id) {
        if (!Pattern.matches("[a-z0-9-]{1,64}", id)) return Optional.empty();   // also blocks illegal RowKey characters
        try { return Optional.of(parse(t.getEntity(PK, id))); }
        catch (TableServiceException e) { if (e.getResponse().getStatusCode() == 404) return Optional.empty(); throw e; }
    }
}
