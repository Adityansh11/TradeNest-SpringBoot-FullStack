package com.adityansh.tradenest.gateway;

import com.adityansh.tradenest.common.web.AuthUser;
import com.adityansh.tradenest.common.web.JwtService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.Map;

/** Reverse proxy for /api/**: validates the JWT once at the edge, then forwards to the owning service. */
@RestController
public class ProxyController {

    private static final int MAX_BODY = 64 * 1024;

    private final RouteTable routes;
    private final JwtService jwt;
    private final RestClient client;

    public ProxyController(RouteTable routes, JwtService jwt,
                           @Value("${tradenest.gateway.read-timeout-ms:20000}") int readMs) {
        this.routes = routes;
        this.jwt = jwt;
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(2000);
        f.setReadTimeout(readMs);
        f.setOutputStreaming(false); // avoids HttpRetryException when a POST (e.g. login) gets a 401
        this.client = RestClient.builder().requestFactory(f).build();
    }

    private record Upstream(int status, MediaType contentType, byte[] body) {
    }

    @RequestMapping("/api/**")
    public ResponseEntity<byte[]> proxy(HttpServletRequest req, @RequestBody(required = false) byte[] body) {
        String path = req.getRequestURI();
        String lower = path.toLowerCase();
        if (path.contains("..") || path.contains("//") || path.contains("\\") || lower.contains("%2e") || lower.contains("%2f")) {
            return error(HttpStatus.BAD_REQUEST, "Bad request path");
        }
        RouteTable.Route route = routes.find(path);
        if (route == null) {
            return error(HttpStatus.NOT_FOUND, "Not found");
        }
        if (body != null && body.length > MAX_BODY) {
            return error(HttpStatus.PAYLOAD_TOO_LARGE, "Request too large");
        }

        String auth = req.getHeader(HttpHeaders.AUTHORIZATION);
        if (!route.open()) {
            AuthUser user = verify(auth);
            if (user == null) {
                return error(HttpStatus.UNAUTHORIZED, "Authentication required");
            }
            if (route.admin() && !"ADMIN".equals(user.role())) {
                return error(HttpStatus.FORBIDDEN, "You do not have permission to do that");
            }
        }

        String query = req.getQueryString();
        URI uri = URI.create(route.target() + path + (query == null ? "" : "?" + query));
        HttpMethod method = HttpMethod.valueOf(req.getMethod());

        try {
            RestClient.RequestBodySpec spec = client.method(method).uri(uri)
                    .headers(h -> {
                        copy(req, h, HttpHeaders.CONTENT_TYPE);
                        copy(req, h, HttpHeaders.ACCEPT);
                        copy(req, h, HttpHeaders.AUTHORIZATION);
                        h.set("X-Forwarded-For", req.getRemoteAddr()); // never trust a client-supplied value
                    });
            if (body != null && body.length > 0) {
                spec = spec.body(body);
            }
            Upstream res = spec.exchange((rq, rs) -> new Upstream(rs.getStatusCode().value(),
                    rs.getHeaders().getContentType(), rs.getBody().readAllBytes()));

            HttpHeaders out = new HttpHeaders();
            if (res.contentType() != null) {
                out.setContentType(res.contentType());
            }
            out.setCacheControl("no-store");
            return ResponseEntity.status(res.status()).headers(out).body(res.body());
        } catch (ResourceAccessException e) {
            return error(HttpStatus.SERVICE_UNAVAILABLE, "The " + route.service() + " is not reachable right now. Please try again shortly.");
        } catch (RuntimeException e) {
            return error(HttpStatus.BAD_GATEWAY, "Upstream error");
        }
    }

    private AuthUser verify(String header) {
        if (header == null || !header.startsWith("Bearer ")) {
            return null;
        }
        try {
            return jwt.parse(header.substring(7).trim());
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    private static void copy(HttpServletRequest req, HttpHeaders h, String name) {
        String v = req.getHeader(name);
        if (v != null) {
            h.set(name, v);
        }
    }

    private static ResponseEntity<byte[]> error(HttpStatus status, String message) {
        String json = "{\"message\":\"" + message.replace("\"", "'") + "\"}";
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .body(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
