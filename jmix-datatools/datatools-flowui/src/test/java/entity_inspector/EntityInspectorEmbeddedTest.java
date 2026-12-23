/*
 * Copyright 2026 Haulmont.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package entity_inspector;

import com.google.common.collect.ImmutableMap;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.router.RouteParameters;
import io.jmix.core.DataManager;
import io.jmix.core.Id;
import io.jmix.core.Metadata;
import io.jmix.datatoolsflowui.view.entityinspector.EntityInspectorDetailView;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.data.EntityValueSource;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.flowui.testassist.UiTestUtils;
import io.jmix.flowui.util.OperationResult;
import io.jmix.flowui.view.navigation.UrlParamSerializer;
import io.jmix.flowui.view.navigation.ViewNavigationSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import test_support.EntityInspectorUiTestConfiguration;
import test_support.TestFullAccessUiAuthenticator;
import test_support.entity.InspectorAddress;
import test_support.entity.InspectorEmbeddedOwner;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

@UiTest(authenticator = TestFullAccessUiAuthenticator.class)
@SpringBootTest(classes = EntityInspectorUiTestConfiguration.class)
public class EntityInspectorEmbeddedTest {

    @Autowired
    DataManager dataManager;
    @Autowired
    Metadata metadata;
    @Autowired
    ViewNavigationSupport navigationSupport;
    @Autowired
    UrlParamSerializer urlParamSerializer;
    @Autowired
    JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("delete from TEST_INSPECTOR_EMBEDDED_OWNER");
    }

    @Test
    void newEntity_embeddedValueIsSaved() {
        EntityInspectorDetailView view = navigateToInspector(EntityInspectorDetailView.NEW_ENTITY_ID);

        findField(view, "city").setValue("London");
        save(view);

        assertEquals("London", reload((InspectorEmbeddedOwner) view.getEditedEntity()).getAddress().getCity());
    }

    @Test
    void existingEntityWithNullEmbedded_embeddedValueIsSaved() {
        InspectorEmbeddedOwner owner = createOwner(null);
        EntityInspectorDetailView view = navigateToInspector(owner);

        findField(view, "city").setValue("London");
        findField(view, "street").setValue("Baker Street");
        save(view);

        InspectorAddress address = reload(owner).getAddress();
        assertEquals("London", address.getCity());
        assertEquals("Baker Street", address.getStreet());
    }

    @Test
    void existingEntityWithNullEmbedded_changesAfterSaveWithoutClosingAreSaved() {
        InspectorEmbeddedOwner owner = createOwner(null);
        EntityInspectorDetailView view = navigateToInspector(owner);

        findField(view, "city").setValue("London");
        save(view);
        findField(view, "city").setValue("Paris");
        save(view);

        assertEquals("Paris", reload(owner).getAddress().getCity());
    }

    @Test
    void existingEntityWithEmbedded_changesAfterSaveWithoutClosingAreSaved() {
        InspectorEmbeddedOwner owner = createOwner("Rome");
        EntityInspectorDetailView view = navigateToInspector(owner);

        findField(view, "city").setValue("London");
        save(view);
        findField(view, "city").setValue("Paris");
        save(view);

        assertEquals("Paris", reload(owner).getAddress().getCity());
    }

    @Test
    void existingEntityWithNullEmbedded_isNotModifiedByOpening() {
        InspectorEmbeddedOwner owner = createOwner(null);

        EntityInspectorDetailView view = navigateToInspector(owner);

        assertFalse(view.hasUnsavedChanges());
        assertNull(((InspectorEmbeddedOwner) view.getEditedEntity()).getAddress());
    }

    private void save(EntityInspectorDetailView view) {
        assertEquals(OperationResult.Status.SUCCESS, view.save().getStatus());
    }

    private InspectorEmbeddedOwner createOwner(String city) {
        InspectorEmbeddedOwner owner = metadata.create(InspectorEmbeddedOwner.class);
        owner.setName("owner");
        if (city != null) {
            InspectorAddress address = metadata.create(InspectorAddress.class);
            address.setCity(city);
            owner.setAddress(address);
        }
        return dataManager.save(owner);
    }

    private InspectorEmbeddedOwner reload(InspectorEmbeddedOwner owner) {
        return dataManager.load(Id.of(owner)).one();
    }

    private EntityInspectorDetailView navigateToInspector(InspectorEmbeddedOwner owner) {
        return navigateToInspector(urlParamSerializer.serialize(owner.getId()));
    }

    private EntityInspectorDetailView navigateToInspector(String serializedEntityId) {
        navigationSupport.navigate(EntityInspectorDetailView.class, new RouteParameters(ImmutableMap.of(
                EntityInspectorDetailView.ROUTE_PARAM_NAME,
                urlParamSerializer.serialize(metadata.getClass(InspectorEmbeddedOwner.class).getName()),
                EntityInspectorDetailView.ROUTE_PARAM_ID, serializedEntityId
        )));
        return UiTestUtils.getCurrentView();
    }

    @SuppressWarnings("unchecked")
    private TypedTextField<String> findField(EntityInspectorDetailView view, String property) {
        return descendants(view.getContent())
                .filter(TypedTextField.class::isInstance)
                .map(component -> (TypedTextField<String>) component)
                .filter(field -> field.getValueSource() instanceof EntityValueSource<?, ?> valueSource
                        && property.equals(valueSource.getMetaPropertyPath().toPathString()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("The field is not found: " + property));
    }

    private Stream<Component> descendants(Component component) {
        return Stream.concat(Stream.of(component), component.getChildren().flatMap(this::descendants));
    }
}
