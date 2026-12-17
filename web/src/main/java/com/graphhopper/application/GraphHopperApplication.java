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
package com.graphhopper.application;

import com.graphhopper.application.cli.ImportCommand;
import com.graphhopper.application.cli.MatchCommand;
import com.graphhopper.application.util.ServerConfigLoader;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * The GraphHopper web application, now served by Spring Boot.
 *
 * <p>The command line keeps the shape of the original: {@code server <config>},
 * {@code import <config>} and {@code match --file <config> --profile <name> <gpx>...}.
 */
@SpringBootApplication(scanBasePackages = "com.graphhopper")
public class GraphHopperApplication {

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.err.println("usage: server <config.yml> | import <config.yml> | match --file <config.yml> --profile <name> <gpx>...");
            System.exit(1);
        }
        switch (args[0]) {
            case "server" -> runServer(args);
            case "import" -> new ImportCommand().run(ServerConfigLoader.load(Path.of(args[1])).configuration());
            case "match" -> new MatchCommand().run(Arrays.copyOfRange(args, 1, args.length));
            default -> {
                System.err.println("unknown command: " + args[0]);
                System.exit(1);
            }
        }
    }

    private static void runServer(String[] args) throws IOException {
        Path config = Path.of(args[1]);
        ServerConfigLoader.Loaded loaded = ServerConfigLoader.load(config);
        SpringApplication application = new SpringApplication(GraphHopperApplication.class);
        Map<String, Object> defaults = new HashMap<>();
        defaults.put("server.port", loaded.applicationPort());
        defaults.put("graphhopper.config", config.toAbsolutePath().toString());
        defaults.put("gtfs.enabled", String.valueOf(loaded.graphHopper().has("gtfs.file")));
        application.setDefaultProperties(defaults);
        application.run();
    }
}
