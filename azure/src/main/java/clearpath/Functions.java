package clearpath;
import com.microsoft.azure.functions.*;
import com.microsoft.azure.functions.annotation.*;
import java.util.*;

public class Functions {
    // AzureWebJobsStorage is set automatically on every Function App; we reuse that storage account for the Table.
    private static final GuidesApi API = new GuidesApi(new TableGuideStore(System.getenv("AzureWebJobsStorage")));

    /** Public URL: https://<app>.azurewebsites.net/api/guides, /api/guides/{id}, /api/search?q=... */
    @FunctionName("api")
    public HttpResponseMessage run(
            @HttpTrigger(name = "req", methods = {HttpMethod.GET, HttpMethod.OPTIONS}, authLevel = AuthorizationLevel.ANONYMOUS, route = "{*path}")
            HttpRequestMessage<Optional<String>> req, @BindingName("path") String path, ExecutionContext ctx) {
        var r = API.handle(req.getHttpMethod().name(), "/" + path, req.getQueryParameters());
        HttpStatusType status = () -> r.status();
        return req.createResponseBuilder(status).header("Content-Type", "application/json; charset=utf-8")
            .header("X-Content-Type-Options", "nosniff").header("Cache-Control", r.status() == 200 ? "public, max-age=300" : "no-store").body(r.body()).build();
    }
}
