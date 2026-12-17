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

import com.graphhopper.GraphHopperConfig;
import com.graphhopper.http.RealtimeConfiguration;

/**
 * The runtime configuration of the web application: the GraphHopper block and the GTFS realtime
 * block, as the YAML file carries them. The server port is a property of the embedded server.
 */
public class GraphHopperServerConfiguration {

    private final GraphHopperConfig graphhopper;
    private final RealtimeConfiguration gtfsRealtime;

    public GraphHopperServerConfiguration(GraphHopperConfig graphhopper, RealtimeConfiguration gtfsRealtime) {
        this.graphhopper = graphhopper;
        this.gtfsRealtime = gtfsRealtime;
    }

    public GraphHopperConfig getGraphHopperConfiguration() {
        return graphhopper;
    }

    public RealtimeConfiguration gtfsrealtime() {
        return gtfsRealtime;
    }
}
