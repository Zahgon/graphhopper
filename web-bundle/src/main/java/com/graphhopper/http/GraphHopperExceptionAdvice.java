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

import com.graphhopper.jackson.MultiException;
import com.graphhopper.util.Helper;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringWriter;

/**
 * The shared error contract of the web tier: every exception leaves as the same envelope the
 * original application produced, as JSON, or as the GPX error document when the client asked for
 * GPX.
 */
@RestControllerAdvice
public class GraphHopperExceptionAdvice {

    private static final Logger logger = LoggerFactory.getLogger(GraphHopperExceptionAdvice.class);
    public static final MediaType GPX = MediaType.valueOf("application/gpx+xml");

    @ExceptionHandler(ParameterValidationException.class)
    public ResponseEntity<JsonErrorEntity> parameterValidation(ParameterValidationException e) {
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON)
                .body(new JsonErrorEntity(java.util.List.of(e.getMessage())));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> illegalArgument(IllegalArgumentException e, HttpServletRequest request) {
        logger.info("bad request: " + (Helper.isEmpty(e.getMessage()) ? "unknown reason" : e.getMessage()), e);
        MultiException errors = new MultiException(e);
        if (wantsGpx(request)) {
            return ResponseEntity.badRequest().contentType(GPX).body(gpxError(errors));
        }
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(errors);
    }

    private static boolean wantsGpx(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        return (accept != null && accept.contains("gpx")) || "gpx".equalsIgnoreCase(request.getParameter("type"));
    }

    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ResponseEntity<JsonErrorEntity> typeMismatch(
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException e) {
        if ("pt.earliest_departure_time".equals(e.getName())) {
            return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON)
                    .body(new JsonErrorEntity(java.util.List.of(
                            "query param pt.earliest_departure_time must be in a ISO-8601 format.")));
        }
        Class<?> required = e.getRequiredType();
        boolean numeric = required != null && (Number.class.isAssignableFrom(required)
                || required.getName().startsWith("java.util.Optional"));
        if (numeric) {
            return ResponseEntity.status(404).contentType(MediaType.APPLICATION_JSON)
                    .body(new JsonErrorEntity(java.util.List.of("HTTP 404 Not Found")));
        }
        Throwable cause = e.getCause();
        String detail = cause != null && cause.getMessage() != null ? cause.getMessage() : String.valueOf(e.getValue());
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON)
                .body(new JsonErrorEntity(java.util.List.of("query param " + e.getName() + " is invalid: " + detail)));
    }

    @ExceptionHandler(org.springframework.web.method.annotation.HandlerMethodValidationException.class)
    public ResponseEntity<JsonErrorEntity> methodValidation(
            org.springframework.web.method.annotation.HandlerMethodValidationException e) {
        java.util.List<String> errors = e.getAllValidationResults().stream()
                .flatMap(result -> {
                    var parameter = result.getMethodParameter();
                    String name = parameter.getParameterName();
                    var requestParam = parameter.getParameterAnnotation(
                            org.springframework.web.bind.annotation.RequestParam.class);
                    if (requestParam != null && !requestParam.name().isEmpty()) {
                        name = requestParam.name();
                    }
                    String query = name;
                    return result.getResolvableErrors().stream()
                            .map(error -> "query param " + query + " " + error.getDefaultMessage());
                })
                .toList();
        logger.info("bad request: " + errors);
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(new JsonErrorEntity(errors));
    }

    @ExceptionHandler(MultiException.class)
    public ResponseEntity<Object> multiException(MultiException e, HttpServletRequest request) {
        logger.info("bad request: " + (Helper.isEmpty(e.getMessage())
                ? (e.getErrors().isEmpty() ? "unknown reason" : e.getErrors().toString())
                : e.getErrors()));
        if (wantsGpx(request)) {
            return ResponseEntity.badRequest().contentType(GPX).body(gpxError(e));
        }
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(e);
    }

    public static String gpxError(MultiException e) {
        if (e.getErrors().isEmpty()) {
            throw new RuntimeException("errorsToXML should not be called with an empty list");
        }
        try {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
            Element gpxElement = doc.createElement("gpx");
            gpxElement.setAttribute("creator", "GraphHopper");
            gpxElement.setAttribute("version", "1.1");
            doc.appendChild(gpxElement);
            Element mdElement = doc.createElement("metadata");
            gpxElement.appendChild(mdElement);
            Element extensionsElement = doc.createElement("extensions");
            mdElement.appendChild(extensionsElement);
            Element messageElement = doc.createElement("message");
            extensionsElement.appendChild(messageElement);
            messageElement.setTextContent(e.getErrors().iterator().next().getMessage());
            Element hintsElement = doc.createElement("hints");
            extensionsElement.appendChild(hintsElement);
            for (Throwable t : e.getErrors()) {
                Element error = doc.createElement("error");
                hintsElement.appendChild(error);
                error.setAttribute("message", t.getMessage());
                error.setAttribute("details", t.getClass().getName());
            }
            StringWriter out = new StringWriter();
            TransformerFactory.newInstance().newTransformer().transform(new DOMSource(doc), new StreamResult(out));
            return out.toString();
        } catch (Exception e2) {
            throw new RuntimeException(e2);
        }
    }
}
