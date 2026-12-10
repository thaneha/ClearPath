package app;
import com.fasterxml.jackson.databind.*;
import java.io.File;
import java.util.Map;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

/** java -cp guides-api.jar app.Seeder <table> <guides.json> [region] */
public class Seeder {
    public static void main(String[] a) throws Exception {
        var b = DynamoDbClient.builder().httpClientBuilder(UrlConnectionHttpClient.builder());
        if (a.length > 2) b.region(Region.of(a[2]));
        try (var db = b.build()) {
            int n = 0;
            for (JsonNode g : new ObjectMapper().readTree(new File(a[1]))) {
                db.putItem(PutItemRequest.builder().tableName(a[0]).item(Map.of(
                    "id", AttributeValue.fromS(g.get("id").asText()), "title", AttributeValue.fromS(g.get("title").asText()),
                    "category", AttributeValue.fromS(g.get("category").asText()), "json", AttributeValue.fromS(g.toString()))).build());
                n++;
            }
            System.out.println("Seeded " + n + " guides");
        }
    }
}
