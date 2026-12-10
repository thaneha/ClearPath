package app;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;

/** Dev only: java -cp guides-api.jar app.LocalServer ../data/guides.json  (serves on :8000, no AWS needed) */
public class LocalServer {
    public static void main(String[] a) throws Exception {
        Handler h = new Handler(new InMemoryGuideStore(Path.of(a[0])), "*");
        HttpServer s = HttpServer.create(new InetSocketAddress(8000), 0);
        s.createContext("/", x -> {
            Map<String, String> qs = new HashMap<>();
            String raw = x.getRequestURI().getRawQuery();
            if (raw != null) for (String kv : raw.split("&")) { String[] p = kv.split("=", 2);
                qs.put(java.net.URLDecoder.decode(p[0], StandardCharsets.UTF_8), p.length > 1 ? java.net.URLDecoder.decode(p[1], StandardCharsets.UTF_8) : ""); }
            var ctx = APIGatewayV2HTTPEvent.RequestContext.builder().withHttp(
                APIGatewayV2HTTPEvent.RequestContext.Http.builder().withMethod(x.getRequestMethod()).build()).build();
            var r = h.handleRequest(APIGatewayV2HTTPEvent.builder().withRawPath(x.getRequestURI().getPath()).withQueryStringParameters(qs).withRequestContext(ctx).build(), null);
            r.getHeaders().forEach((k, v) -> x.getResponseHeaders().add(k, v));
            byte[] b = r.getBody() == null ? new byte[0] : r.getBody().getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(r.getStatusCode(), b.length == 0 ? -1 : b.length);
            if (b.length > 0) x.getResponseBody().write(b); x.close();
        });
        s.start(); System.out.println("API on http://localhost:8000");
    }
}
