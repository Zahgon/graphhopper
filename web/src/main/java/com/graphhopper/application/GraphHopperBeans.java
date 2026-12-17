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

import com.graphhopper.GraphHopper;
import com.graphhopper.GraphHopperConfig;
import com.graphhopper.application.util.ServerConfigLoader;
import com.graphhopper.config.Profile;
import com.graphhopper.gtfs.GtfsStorage;
import com.graphhopper.gtfs.PtRouter;
import com.graphhopper.gtfs.PtRouterFreeWalkImpl;
import com.graphhopper.gtfs.PtRouterImpl;
import com.graphhopper.gtfs.PtRouterTripBasedImpl;
import com.graphhopper.gtfs.RealtimeFeed;
import com.graphhopper.http.GHRequestTransformer;
import com.graphhopper.http.GraphHopperManaged;
import com.graphhopper.http.ProfileResolver;
import com.graphhopper.http.RealtimeFeedLoadingCache;
import com.graphhopper.http.RealtimeConfiguration;
import com.graphhopper.isochrone.algorithm.JTSTriangulator;
import com.graphhopper.isochrone.algorithm.Triangulator;
import com.graphhopper.matching.MapMatching;
import com.graphhopper.resources.MapMatchingResource;
import com.graphhopper.routing.util.EncodingManager;
import com.graphhopper.storage.BaseGraph;
import com.graphhopper.storage.index.LocationIndex;
import com.graphhopper.util.TranslationMap;
import com.graphhopper.util.details.PathDetailsBuilderFactory;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Wires the GraphHopper engine into Spring: the import lifecycle, the graph, and the
 * collaborators the web resources inject.
 */
@Configuration
public class GraphHopperBeans {

    @Bean
    public ServerConfigLoader.Loaded loaded(@Value("${graphhopper.config}") String configPath) throws IOException {
        return ServerConfigLoader.load(Path.of(configPath));
    }

    @Bean
    public GraphHopperConfig graphHopperConfig(ServerConfigLoader.Loaded loaded) {
        return loaded.graphHopper();
    }

    @Bean(initMethod = "start", destroyMethod = "stop")
    public GraphHopperManaged graphHopperManaged(GraphHopperConfig configuration) {
        return new GraphHopperManaged(configuration);
    }

    @Bean
    public GraphHopper graphHopper(GraphHopperManaged managed) {
        return managed.getGraphHopper();
    }

    @Bean
    public LocationIndex locationIndex(GraphHopper graphHopper) {
        return graphHopper.getLocationIndex();
    }

    @Bean
    public EncodingManager encodingManager(GraphHopper graphHopper) {
        return graphHopper.getEncodingManager();
    }

    @Bean
    public BaseGraph baseGraph(GraphHopper graphHopper) {
        return graphHopper.getBaseGraph();
    }

    @Bean
    public TranslationMap translationMap(GraphHopper graphHopper) {
        return graphHopper.getTranslationMap();
    }

    @Bean
    public ProfileResolver profileResolver(GraphHopper graphHopper) {
        List<Profile> profiles = graphHopper.getProfiles();
        return new ProfileResolver(profiles);
    }

    @Bean
    public PathDetailsBuilderFactory pathDetailsBuilderFactory(GraphHopper graphHopper) {
        return graphHopper.getPathDetailsBuilderFactory();
    }

    @Bean
    public MapMatchingResource.MapMatchingRouterFactory mapMatchingRouterFactory(GraphHopper graphHopper) {
        return hints -> MapMatching.routerFromGraphHopper(graphHopper, hints);
    }

    @Bean
    public GHRequestTransformer ghRequestTransformer() {
        return request -> request;
    }

    @Bean(name = "hasElevation")
    public Boolean hasElevation(GraphHopper graphHopper) {
        return graphHopper.hasElevation();
    }

    @Bean
    public Triangulator triangulator(GraphHopper graphHopper) {
        return new JTSTriangulator(graphHopper.getRouterConfig());
    }

    @Bean
    public GtfsStorage gtfsStorage(GraphHopper graphHopper) {
        return graphHopper instanceof com.graphhopper.gtfs.GraphHopperGtfs gtfs ? gtfs.getGtfsStorage() : null;
    }

    @Bean
    @ConditionalOnProperty(name = "gtfs.enabled", havingValue = "true")
    public PtRouter ptRouter(GraphHopperConfig configuration, GraphHopper graphHopper, GtfsStorage gtfsStorage,
                             TranslationMap translationMap, BaseGraph baseGraph, EncodingManager encodingManager,
                             LocationIndex locationIndex, PathDetailsBuilderFactory pathDetailsBuilderFactory,
                             RealtimeFeed realtimeFeed) {
        if (configuration.getBool("gtfs.free_walk", false)) {
            return new PtRouterFreeWalkImpl(configuration, translationMap, baseGraph, encodingManager, locationIndex, gtfsStorage, realtimeFeed, pathDetailsBuilderFactory);
        } else if (configuration.getBool("gtfs.trip_based", false)) {
            return new PtRouterTripBasedImpl(graphHopper, configuration, translationMap, baseGraph, encodingManager, locationIndex, gtfsStorage, pathDetailsBuilderFactory);
        }
        return new PtRouterImpl(configuration, translationMap, baseGraph, encodingManager, locationIndex, gtfsStorage, realtimeFeed, pathDetailsBuilderFactory);
    }

    @Bean(name = "classic")
    @ConditionalOnProperty(name = "gtfs.enabled", havingValue = "true")
    public PtRouter classicPtRouter(GraphHopperConfig configuration, BaseGraph baseGraph, EncodingManager encodingManager,
                                    LocationIndex locationIndex, GtfsStorage gtfsStorage, TranslationMap translationMap,
                                    PathDetailsBuilderFactory pathDetailsBuilderFactory, RealtimeFeed realtimeFeed) {
        return new PtRouterImpl(configuration, translationMap, baseGraph, encodingManager, locationIndex, gtfsStorage, realtimeFeed, pathDetailsBuilderFactory);
    }

    @Bean(name = "free_walk")
    @ConditionalOnProperty(name = "gtfs.enabled", havingValue = "true")
    public PtRouter freeWalkPtRouter(GraphHopperConfig configuration, BaseGraph baseGraph, EncodingManager encodingManager,
                                     LocationIndex locationIndex, GtfsStorage gtfsStorage, TranslationMap translationMap,
                                     PathDetailsBuilderFactory pathDetailsBuilderFactory, RealtimeFeed realtimeFeed) {
        return new PtRouterFreeWalkImpl(configuration, translationMap, baseGraph, encodingManager, locationIndex, gtfsStorage, realtimeFeed, pathDetailsBuilderFactory);
    }

    @Bean(name = "trip_based")
    @ConditionalOnProperty(name = "gtfs.enabled", havingValue = "true")
    public PtRouter tripBasedPtRouter(GraphHopper graphHopper, GraphHopperConfig configuration, BaseGraph baseGraph,
                                      EncodingManager encodingManager, LocationIndex locationIndex, GtfsStorage gtfsStorage,
                                      TranslationMap translationMap, PathDetailsBuilderFactory pathDetailsBuilderFactory) {
        return new PtRouterTripBasedImpl(graphHopper, configuration, translationMap, baseGraph, encodingManager, locationIndex, gtfsStorage, pathDetailsBuilderFactory);
    }

    @Bean
    public RealtimeFeed realtimeFeed(ServerConfigLoader.Loaded loaded, GraphHopper graphHopper) {
        RealtimeConfiguration configuration = loaded.gtfsRealtime();
        if (configuration.getFeeds().isEmpty()) {
            return RealtimeFeed.empty();
        }
        HttpClient httpClient = HttpClients.createDefault();
        RealtimeFeedLoadingCache cache = new RealtimeFeedLoadingCache(
                (com.graphhopper.gtfs.GraphHopperGtfs) graphHopper, httpClient, configuration);
        cache.start();
        return cache.provide();
    }
}
