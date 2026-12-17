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
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.graphhopper.GraphHopperConfig;
import com.graphhopper.application.GraphHopperApplication;
import com.graphhopper.application.GraphHopperServerConfiguration;
import com.graphhopper.config.CHProfile;
import com.graphhopper.config.LMProfile;
import com.graphhopper.config.Profile;
import com.graphhopper.http.FeedConfiguration;
import com.graphhopper.http.RealtimeConfiguration;
import com.graphhopper.json.Statement;
import com.graphhopper.util.CustomModel;
import com.graphhopper.util.PMap;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Starts the migrated Spring Boot application for one integration test class on a random port,
 * the role the old Dropwizard test extension played. The GraphHopper configuration is written to
 * a temporary YAML file of the same shape the server reads.
 */
public final class SpringAppExtension {

    private final GraphHopperServerConfiguration configuration;
    private ConfigurableApplicationContext context;
    private int localPort;

    public SpringAppExtension(GraphHopperServerConfiguration configuration) {
        this.configuration = configuration;
    }

    public int getLocalPort() {
        return localPort;
    }

    public String url(String path) {
        return "http://localhost:" + localPort + (path.startsWith("/") ? path : "/" + path);
    }

    public HttpTarget target(String path) {
        return new HttpTarget("http://localhost:" + localPort, path);
    }

    void start() throws IOException {
        Path configFile = writeConfig(configuration);
        SpringApplication application = new SpringApplication(GraphHopperApplication.class);
        Map<String, Object> defaults = new LinkedHashMap<>();
        defaults.put("server.port", "0");
        defaults.put("graphhopper.config", configFile.toAbsolutePath().toString());
        defaults.put("gtfs.enabled", String.valueOf(configuration.getGraphHopperConfiguration().has("gtfs.file")));
        application.setDefaultProperties(defaults);
        context = application.run();
        localPort = Integer.parseInt(context.getEnvironment().getProperty("local.server.port", "0"));
    }

    void stop() {
        if (context != null) {
            context.close();
            context = null;
        }
    }

    private static Path writeConfig(GraphHopperServerConfiguration configuration) throws IOException {
        GraphHopperConfig graphHopper = configuration.getGraphHopperConfiguration();
        Map<String, Object> block = new LinkedHashMap<>();
        PMap map = graphHopper.asPMap();
        block.putAll(map.toMap());
        if (!graphHopper.getProfiles().isEmpty()) {
            block.put("profiles", profiles(graphHopper.getProfiles()));
        }
        if (!graphHopper.getCHProfiles().isEmpty()) {
            block.put("profiles_ch", graphHopper.getCHProfiles().stream().map(SpringAppExtension::chProfile).toList());
        }
        if (!graphHopper.getLMProfiles().isEmpty()) {
            block.put("profiles_lm", graphHopper.getLMProfiles().stream().map(SpringAppExtension::lmProfile).toList());
        }
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("graphhopper", block);
        root.put("server", Map.of(
                "application_connectors", List.of(Map.of("type", "http", "port", 0, "bind_host", "localhost")),
                "admin_connectors", List.of(Map.of("type", "http", "port", 0, "bind_host", "localhost"))));
        RealtimeConfiguration realtime = configuration.gtfsrealtime();
        if (realtime != null && !realtime.getFeeds().isEmpty()) {
            List<Map<String, Object>> feeds = new ArrayList<>();
            for (FeedConfiguration feed : realtime.getFeeds()) {
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("url", feed.getUrl());
                entry.put("feed_id", feed.getFeedId());
                if (feed.getAgencyId() != null) {
                    entry.put("agency_id", feed.getAgencyId());
                }
                feeds.add(entry);
            }
            root.put("gtfsrealtime", Map.of("feeds", feeds));
        }
        Path directory = Files.createTempDirectory("gh-spring-config");
        Path file = directory.resolve("config.yml");
        new ObjectMapper(new YAMLFactory()).writeValue(file.toFile(), root);
        return file;
    }

    private static List<Map<String, Object>> profiles(List<Profile> profiles) {
        List<Map<String, Object>> rows = new ArrayList<>();
        ObjectMapper mapper = new ObjectMapper();
        for (Profile profile : profiles) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", profile.getName());
            Object modelFiles = profile.getHints().getObject("custom_model_files", null);
            if (modelFiles != null) {
                row.put("custom_model_files", modelFiles);
            } else if (profile.getCustomModel() != null) {
                row.put("custom_model", customModel(profile.getCustomModel()));
            }
            if (profile.getTurnCostsConfig() != null) {
                row.put("turn_costs", mapper.convertValue(profile.getTurnCostsConfig(), Map.class));
            }
            rows.add(row);
        }
        return rows;
    }

    private static Map<String, Object> chProfile(CHProfile profile) {
        return Map.of("profile", profile.getProfile());
    }

    private static Map<String, Object> lmProfile(LMProfile profile) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("profile", profile.getProfile());
        if (profile.usesOtherPreparation()) {
            row.put("preparation_profile", profile.getPreparationProfile());
        }
        if (profile.getMaximumLMWeight() >= 0) {
            row.put("maximum_lm_weight", profile.getMaximumLMWeight());
        }
        return row;
    }

    private static Map<String, Object> customModel(CustomModel model) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("distance_influence", model.getDistanceInfluence());
        if (!model.getSpeed().isEmpty()) {
            row.put("speed", statements(model.getSpeed()));
        }
        if (!model.getPriority().isEmpty()) {
            row.put("priority", statements(model.getPriority()));
        }
        if (!model.getTurnPenalty().isEmpty()) {
            row.put("turn_penalty", statements(model.getTurnPenalty()));
        }
        return row;
    }

    private static List<Map<String, Object>> statements(List<Statement> statements) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Statement statement : statements) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put(statement.keyword().getName(), statement.condition());
            if (statement.isBlock()) {
                row.put("do", statements(statement.doBlock()));
            } else {
                row.put(statement.operation().getName(), statement.value());
            }
            rows.add(row);
        }
        return rows;
    }
}
