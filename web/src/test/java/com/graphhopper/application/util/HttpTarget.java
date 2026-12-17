/*
 *  Licensed to GraphHopper GmbH under one or more contributor
 *  license agreements. See the NOTICE file distributed with this work for
 *  additional information regarding copyright ownership.
 *
 *  GraphHopper GmbH licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except in
 *  compliance with the License. You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package com.graphhopper.application.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.graphhopper.jackson.Jackson;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A real HTTP target against the running server, the small part of the old client's fluent API
 * the integration tests use, backed by the JDK HTTP client.
 */
public final class HttpTarget {

    private static final ObjectMapper MAPPER = Jackson.newObjectMapper()
            .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    private final String base;
    private final String path;
    private final Map<String, List<String>> query = new LinkedHashMap<>();

    HttpTarget(String base, String path) {
        this.base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        this.path = path.startsWith("/") ? path : "/" + path;
    }

    public HttpTarget queryParam(String name, Object value) {
        query.computeIfAbsent(name, key -> new ArrayList<>()).add(String.valueOf(value));
        return this;
    }

    public Request request(String... mediaTypes) {
        Request request = new Request(this);
        if (mediaTypes.length > 0) {
            request.accept(mediaTypes[0]);
        }
        return request;
    }

    private URI uri() {
        StringBuilder url = new StringBuilder(base).append(path);
        char separator = path.contains("?") ? '&' : '?';
        for (Map.Entry<String, List<String>> entry : query.entrySet()) {
            for (String value : entry.getValue()) {
                url.append(separator).append(encode(entry.getKey())).append('=').append(encode(value));
                separator = '&';
            }
        }
        return URI.create(url.toString());
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static Response send(HttpRequest request) {
        try {
            HttpResponse<byte[]> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofByteArray());
            return new Response(response.statusCode(), response.body(), response.headers().map());
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new RuntimeException("request failed: " + request.uri(), e);
        }
    }

    /** The per-request builder. */
    public static final class Request {

        private final HttpTarget target;
        private final Map<String, String> headers = new LinkedHashMap<>();

        private Request(HttpTarget target) {
            this.target = target;
        }

        public Request accept(String mediaType) {
            headers.put("Accept", mediaType);
            return this;
        }

        public Request header(String name, Object value) {
            headers.put(name, String.valueOf(value));
            return this;
        }

        public <T> T get(Class<T> type) {
            return get().readEntity(type);
        }

        public Response get() {
            return send(builder().GET().build());
        }

        public <T> T post(HttpEntity entity, Class<T> type) {
            return post(entity).readEntity(type);
        }

        public Response post(HttpEntity entity) {
            HttpRequest.BodyPublisher body = HttpRequest.BodyPublishers.ofByteArray(entity.body());
            return send(builder().header("Content-Type", entity.mediaType()).POST(body).build());
        }

        public BuiltRequest buildGet() {
            return new BuiltRequest(builder().GET());
        }

        public BuiltRequest buildPost(HttpEntity entity) {
            HttpRequest.BodyPublisher body = HttpRequest.BodyPublishers.ofByteArray(entity.body());
            return new BuiltRequest(builder().header("Content-Type", entity.mediaType()).POST(body));
        }

        private HttpRequest.Builder builder() {
            HttpRequest.Builder builder = HttpRequest.newBuilder(target.uri()).timeout(Duration.ofMinutes(5));
            headers.forEach(builder::header);
            return builder;
        }
    }

    /** A request built before invocation. */
    public static final class BuiltRequest {

        private final HttpRequest.Builder builder;

        private BuiltRequest(HttpRequest.Builder builder) {
            this.builder = builder;
        }

        public Response invoke() {
            return send(builder.build());
        }
    }

    /** The response, with the old client's status and entity accessors. */
    public static final class Response implements AutoCloseable {

        private final int status;
        private final byte[] body;
        private final Map<String, List<String>> headers;

        private Response(int status, byte[] body, Map<String, List<String>> headers) {
            this.status = status;
            this.body = body;
            this.headers = headers;
        }

        public int getStatus() {
            return status;
        }

        public String getHeaderString(String name) {
            for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
                if (entry.getKey().equalsIgnoreCase(name) && !entry.getValue().isEmpty()) {
                    return entry.getValue().get(0);
                }
            }
            return null;
        }

        public String getMediaType() {
            String contentType = getHeaderString("Content-Type");
            return contentType == null ? null : contentType.split(";", 2)[0].trim();
        }

        public <T> T readEntity(Class<T> type) {
            if (type == byte[].class) {
                @SuppressWarnings("unchecked") T value = (T) body;
                return value;
            }
            if (type == String.class) {
                @SuppressWarnings("unchecked") T value = (T) new String(body, StandardCharsets.UTF_8);
                return value;
            }
            if (type == InputStream.class) {
                @SuppressWarnings("unchecked") T value = (T) new ByteArrayInputStream(body);
                return value;
            }
            try {
                return MAPPER.readValue(body, type);
            } catch (IOException e) {
                throw new RuntimeException("cannot read " + type.getSimpleName()
                        + " from " + new String(body, StandardCharsets.UTF_8), e);
            }
        }

        @Override
        public void close() {
        }
    }
}
