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

package component.genericfilter

import component.genericfilter.view.GenericFilterApiTestView
import io.jmix.flowui.Actions
import io.jmix.flowui.OpenedDialogWindows
import io.jmix.flowui.action.genericfilter.GenericFilterAddConditionAction
import io.jmix.flowui.app.filter.condition.AddConditionView
import io.jmix.flowui.component.UiComponentUtils
import io.jmix.flowui.component.genericfilter.GenericFilter
import io.jmix.flowui.entity.filter.PropertyFilterCondition
import io.jmix.flowui.kit.component.button.JmixButton
import org.springframework.boot.test.context.SpringBootTest
import test_support.spec.FlowuiTestSpecification

@SpringBootTest
class GenericFilterAddConditionActionTest extends FlowuiTestSpecification {

    void setup() {
        registerViewBasePackages("component.genericfilter.view", "io.jmix.flowui.app")
    }

    def "double click on the 'Select' button adds the condition once"() {
        given: "a condition selected in the 'Add condition' dialog"
        GenericFilter filter = navigateToView(GenericFilterApiTestView).genericFilter
        def dialog = openAddConditionDialog(filter)
        selectCondition(dialog, "number")

        when: "the second click is sent before the dialog is closed on the client"
        def selectButton = UiComponentUtils.getComponent(dialog, "selectBtn") as JmixButton
        selectButton.click()
        selectButton.click()

        then:
        filter.currentConfiguration.rootLogicalFilterComponent.ownFilterComponents.size() == 1

        when: "the dialog is opened again"
        dialog = openAddConditionDialog(filter)
        selectCondition(dialog, "number")
        (UiComponentUtils.getComponent(dialog, "selectBtn") as JmixButton).click()

        then: "the selection is handled again"
        filter.currentConfiguration.rootLogicalFilterComponent.ownFilterComponents.size() == 2
    }

    def "selection can be repeated after it is rejected by the validator"() {
        given: "a lookup whose validator rejects the first attempt"
        GenericFilter filter = navigateToView(GenericFilterApiTestView).genericFilter
        def dialog = openAddConditionDialog(filter)
        selectCondition(dialog, "number")
        def attempts = 0
        dialog.selectionValidator = { ++attempts > 1 }

        when:
        dialog.handleSelection()

        then:
        filter.currentConfiguration.rootLogicalFilterComponent.ownFilterComponents.empty

        when:
        dialog.handleSelection()

        then:
        filter.currentConfiguration.rootLogicalFilterComponent.ownFilterComponents.size() == 1
    }

    protected AddConditionView openAddConditionDialog(GenericFilter filter) {
        def action = applicationContext.getBean(Actions).create(GenericFilterAddConditionAction.ID)
        action.target = filter
        action.execute()
        return applicationContext.getBean(OpenedDialogWindows).currentDialog.orElseThrow() as AddConditionView
    }

    protected static void selectCondition(AddConditionView dialog, String property) {
        def condition = dialog.conditions.find {
            it instanceof PropertyFilterCondition && it.property == property
        }
        assert condition != null
        dialog.lookupComponent.select(condition)
    }
}
