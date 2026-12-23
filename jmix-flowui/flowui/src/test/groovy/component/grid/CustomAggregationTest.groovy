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

package component.grid

import io.jmix.core.Metadata
import io.jmix.flowui.UiComponents
import io.jmix.flowui.component.AggregationInfo
import io.jmix.flowui.component.grid.DataGrid
import io.jmix.flowui.data.aggregation.Aggregation
import io.jmix.flowui.data.aggregation.Aggregations
import io.jmix.flowui.data.aggregation.impl.CountAggregation
import io.jmix.flowui.data.aggregation.impl.LongAggregation
import io.jmix.flowui.data.grid.ContainerDataGridItems
import io.jmix.flowui.model.DataComponents
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.core.annotation.Order
import org.springframework.test.context.ContextConfiguration
import test_support.entity.AggregationTestEntity
import test_support.spec.FlowuiTestSpecification

import java.time.Duration

@SpringBootTest
@ContextConfiguration(classes = [CustomAggregationTestConfiguration])
class CustomAggregationTest extends FlowuiTestSpecification {

    @Autowired
    Aggregations aggregations
    @Autowired
    UiComponents uiComponents
    @Autowired
    Metadata metadata
    @Autowired
    DataComponents dataComponents

    def "an aggregation bean is registered for a class without a built-in aggregation"() {
        expect:
        aggregations.get(Duration).sum([Duration.ofMinutes(1), Duration.ofMinutes(2)]) == Duration.ofMinutes(3)
    }

    def "the bean with the highest precedence is used among the beans for the same class"() {
        expect:
        aggregations.get(Duration) instanceof DurationAggregation
    }

    def "built-in aggregations are kept"() {
        expect:
        aggregations.get(Long) instanceof LongAggregation
    }

    def "an aggregation bean replaces the built-in aggregation in a data grid"() {
        given: "a string column with the MAX aggregation, which is not supported by the built-in one"
        DataGrid dataGrid = uiComponents.create(DataGrid)
        def propertyPath = metadata.getClass(AggregationTestEntity).getPropertyPath("name")
        dataGrid.addColumn("name", propertyPath)
        def aggregationInfo = new AggregationInfo()
        aggregationInfo.propertyPath = propertyPath
        aggregationInfo.type = AggregationInfo.Type.MAX

        when:
        dataGrid.addAggregation(dataGrid.getColumnByKey("name"), aggregationInfo)
        dataGrid.aggregatable = true
        def container = dataComponents.createCollectionContainer(AggregationTestEntity)
        container.items = [new AggregationTestEntity(name: 'a'), new AggregationTestEntity(name: 'b')]
        dataGrid.items = new ContainerDataGridItems(container)

        then:
        dataGrid.aggregationResults.get(dataGrid.getColumnByKey("name")) == 'b'
    }

    @TestConfiguration
    static class CustomAggregationTestConfiguration {

        @Bean
        @Order(200)
        Aggregation<Duration> lowPrecedenceDurationAggregation() {
            return new CountAggregation<Duration>(Duration)
        }

        @Bean
        @Order(100)
        Aggregation<Duration> durationAggregation() {
            return new DurationAggregation()
        }

        @Bean
        Aggregation<String> stringAggregation() {
            return new MaxStringAggregation()
        }
    }

    static class DurationAggregation extends CountAggregation<Duration> {

        DurationAggregation() {
            super(Duration)
        }

        @Override
        Duration sum(Collection<Duration> items) {
            return items.inject(Duration.ZERO) { result, item -> result + item }
        }
    }

    static class MaxStringAggregation extends CountAggregation<String> {

        MaxStringAggregation() {
            super(String)
        }

        @Override
        String max(Collection<String> items) {
            return items.max()
        }

        @Override
        EnumSet<AggregationInfo.Type> getSupportedAggregationTypes() {
            return EnumSet.of(AggregationInfo.Type.COUNT, AggregationInfo.Type.MAX)
        }
    }
}
