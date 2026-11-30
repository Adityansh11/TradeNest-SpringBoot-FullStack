package com.adityansh.tradenest.common.client;

import com.adityansh.tradenest.common.web.ApiException;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Thin wrapper over RestClient for service-to-service calls with timeouts and the internal key. */
public class ServiceClient {

    private final RestClient client;
    private final String name;

    public ServiceClient(String name, String baseUrl, String internalKey, int connectMs, int readMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectMs);
        factory.setReadTimeout(readMs);
        factory.setOutputStreaming(false);
        this.name = name;
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader("X-Internal-Key", internalKey)
                .build();
    }

    public <T> T get(String uri, ParameterizedTypeReference<T> type, Object... vars) {
        try {
            return client.get().uri(uri, vars).retrieve().body(type);
        } catch (RestClientResponseException e) {
            throw translate(e);
        } catch (RestClientException e) {
            throw ApiException.unavailable(name + " is unavailable right now. Please try again shortly.");
        }
    }

    public <T> T get(String uri, Class<T> type, Object... vars) {
        try {
            return client.get().uri(uri, vars).retrieve().body(type);
        } catch (RestClientResponseException e) {
            throw translate(e);
        } catch (RestClientException e) {
            throw ApiException.unavailable(name + " is unavailable right now. Please try again shortly.");
        }
    }

    private ApiException translate(RestClientResponseException e) {
        int code = e.getStatusCode().value();
        if (code == 404) {
            return ApiException.notFound("Not found");
        }
        if (code >= 400 && code < 500) {
            return new ApiException(HttpStatus.valueOf(code), "Request rejected by " + name);
        }
        return ApiException.unavailable(name + " is unavailable right now. Please try again shortly.");
    }
}
