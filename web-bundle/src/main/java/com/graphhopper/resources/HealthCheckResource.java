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
package com.graphhopper.resources;

import com.graphhopper.GraphHopper;
import jakarta.inject.Inject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * This is a public facing health check. Instead of providing details like an admin
 * health endpoint, this only returns OK/200 or UNHEALTHY/500.
 *
 * @author Robin Boldt
 */
@RestController
@RequestMapping("health")
public class HealthCheckResource {

    private final GraphHopper graphHopper;

    @Inject
    public HealthCheckResource(GraphHopper graphHopper) {
        this.graphHopper = graphHopper;
    }

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> doGet() {
        if (!graphHopper.getBaseGraph().getBounds().isValid()) {
            return ResponseEntity.status(500).body("UNHEALTHY");
        }
        if (!graphHopper.getFullyLoaded()) {
            return ResponseEntity.status(500).body("UNHEALTHY");
        }
        return ResponseEntity.ok("OK");
    }
}
