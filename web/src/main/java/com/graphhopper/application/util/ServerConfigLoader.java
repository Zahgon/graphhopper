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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.graphhopper.GraphHopperConfig;
import com.graphhopper.application.GraphHopperServerConfiguration;
import com.graphhopper.http.RealtimeConfiguration;
import com.graphhopper.jackson.Jackson;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Reads the same YAML the Dropwizard application read: the {@code graphhopper} block, the
 * {@code server} block (only the application port is used by the embedded server) and the
 * {@code gtfs_realtime} block.
 */
public final class ServerConfigLoader {

    public record Loaded(GraphHopperConfig graphHopper, int applicationPort, int adminPort,
                         RealtimeConfiguration gtfsRealtime) {
        public GraphHopperServerConfiguration configuration() {
            return new GraphHopperServerConfiguration(graphHopper, gtfsRealtime);
        }
    }

    private ServerConfigLoader() {
    }

    public static Loaded load(Path file) throws IOException {
        // The Dropwizard configuration factory read the file with snake_case property names and
        // GraphHopper's own Jackson module; the same mapper keeps every documented key working.
        ObjectMapper mapper = Jackson.initObjectMapper(new ObjectMapper(new YAMLFactory()));
        JsonNode root = mapper.readTree(file.toFile());
        GraphHopperConfig graphHopper = root.has("graphhopper")
                ? mapper.treeToValue(root.get("graphhopper"), GraphHopperConfig.class)
                : new GraphHopperConfig();
        int port = root.at("/server/application_connectors/0/port").asInt(8989);
        int adminPort = root.at("/server/admin_connectors/0/port").asInt(8990);
        RealtimeConfiguration realtime = root.has("gtfsrealtime")
                ? mapper.treeToValue(root.get("gtfsrealtime"), RealtimeConfiguration.class)
                : root.has("gtfs_realtime")
                ? mapper.treeToValue(root.get("gtfs_realtime"), RealtimeConfiguration.class)
                : new RealtimeConfiguration();
        return new Loaded(graphHopper, port, adminPort, realtime);
    }
}
