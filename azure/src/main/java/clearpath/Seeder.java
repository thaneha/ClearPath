package clearpath;
import com.azure.data.tables.*;
import com.azure.data.tables.models.TableEntity;
import com.fasterxml.jackson.databind.*;
import java.io.File;

/** STORAGE_CONNECTION="<connection string>" java -cp target/classes:<deps> clearpath.Seeder ../data/guides.json   (see README) */
public class Seeder {
    public static void main(String[] a) throws Exception {
        String cs = System.getenv("STORAGE_CONNECTION");
        if (cs == null) throw new IllegalArgumentException("Set STORAGE_CONNECTION");
        new TableServiceClientBuilder().connectionString(cs).buildClient().createTableIfNotExists(TableGuideStore.TABLE);
        TableClient t = new TableClientBuilder().connectionString(cs).tableName(TableGuideStore.TABLE).buildClient();
        int n = 0;
        for (JsonNode g : new ObjectMapper().readTree(new File(a[0]))) {
            t.upsertEntity(new TableEntity(TableGuideStore.PK, g.get("id").asText()).addProperty("json", g.toString())); n++;
        }
        System.out.println("Seeded " + n + " guides");
    }
}
