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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * A request body with its media type, the small part of the old client's entity API the
 * integration tests use.
 */
public final class HttpEntity {

    private final byte[] body;
    private final String mediaType;

    private HttpEntity(byte[] body, String mediaType) {
        this.body = body;
        this.mediaType = mediaType;
    }

    public static HttpEntity json(String json) {
        return new HttpEntity(json.getBytes(StandardCharsets.UTF_8), "application/json");
    }

    public static HttpEntity xml(InputStream stream) {
        try {
            return new HttpEntity(stream.readAllBytes(), "application/xml");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    byte[] body() {
        return body;
    }

    String mediaType() {
        return mediaType;
    }
}
