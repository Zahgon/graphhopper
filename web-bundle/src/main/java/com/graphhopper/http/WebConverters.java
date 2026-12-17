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
package com.graphhopper.http;

import com.graphhopper.gtfs.GHLocation;
import com.graphhopper.util.shapes.GHPoint;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * The parameter types the JAX-RS parameter classes used to parse, registered with Spring's
 * conversion service.
 */
@Configuration
public class WebConverters implements WebMvcConfigurer {

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverter(String.class, GHPoint.class, GHPoint::fromString);
        registry.addConverter(String.class, GHLocation.class, GHLocation::fromString);
        registry.addConverter(String.class, Duration.class, Duration::parse);
        registry.addConverter(String.class, OffsetDateTime.class, OffsetDateTime::parse);
        registry.addConverter(String.class, OptionalInt.class, value -> OptionalInt.of(Integer.parseInt(value)));
        registry.addConverter(String.class, OptionalLong.class, value -> OptionalLong.of(Long.parseLong(value)));
    }
}
