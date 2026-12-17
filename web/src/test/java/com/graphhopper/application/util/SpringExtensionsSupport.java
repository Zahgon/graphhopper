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

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Starts and stops every static {@link SpringAppExtension} field of the test class, the role the
 * old Dropwizard support extension played for its app extension.
 */
public final class SpringExtensionsSupport implements BeforeAllCallback, AfterAllCallback {

    private final List<SpringAppExtension> apps = new ArrayList<>();

    @Override
    public void beforeAll(ExtensionContext context) throws Exception {
        for (SpringAppExtension app : find(context.getRequiredTestClass())) {
            app.start();
            apps.add(app);
        }
    }

    @Override
    public void afterAll(ExtensionContext context) {
        for (SpringAppExtension app : apps) {
            app.stop();
        }
        apps.clear();
    }

    private static List<SpringAppExtension> find(Class<?> type) throws IllegalAccessException {
        List<SpringAppExtension> found = new ArrayList<>();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) || !SpringAppExtension.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                field.setAccessible(true);
                if (field.get(null) instanceof SpringAppExtension app) {
                    found.add(app);
                }
            }
        }
        return found;
    }
}
