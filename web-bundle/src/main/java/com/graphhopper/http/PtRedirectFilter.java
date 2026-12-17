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

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Requests for the public transport variants of /route and /isochrone (?vehicle=pt or
 * ?profile=pt) are served by /route-pt and /isochrone-pt, exactly as the original forwarded
 * them. The request is rewritten rather than forwarded, so the target controller sees the
 * original query parameters unchanged.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class PtRedirectFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean redirect = "pt".equals(request.getParameter("vehicle")) || "pt".equals(request.getParameter("profile"));
        String target = "/route".equals(path) ? "/route-pt" : "/isochrone".equals(path) ? "/isochrone-pt" : null;
        if (!redirect || target == null) {
            chain.doFilter(request, response);
            return;
        }
        chain.doFilter(new PtRequest(request, target), response);
    }

    /** The same request served at the PT path, without the dispatching parameters. */
    private static final class PtRequest extends HttpServletRequestWrapper {

        private final String target;

        private PtRequest(HttpServletRequest request, String target) {
            super(request);
            this.target = target;
        }

        private static boolean dispatching(String name) {
            return "vehicle".equals(name) || "profile".equals(name);
        }

        @Override
        public String getRequestURI() {
            return target;
        }

        @Override
        public String getServletPath() {
            return target;
        }

        @Override
        public StringBuffer getRequestURL() {
            return new StringBuffer(target);
        }

        @Override
        public String getParameter(String name) {
            return dispatching(name) ? null : super.getParameter(name);
        }

        @Override
        public String[] getParameterValues(String name) {
            return dispatching(name) ? null : super.getParameterValues(name);
        }

        @Override
        public Map<String, String[]> getParameterMap() {
            Map<String, String[]> filtered = new LinkedHashMap<>();
            super.getParameterMap().forEach((name, values) -> {
                if (!dispatching(name)) {
                    filtered.put(name, values);
                }
            });
            return filtered;
        }
    }
}
