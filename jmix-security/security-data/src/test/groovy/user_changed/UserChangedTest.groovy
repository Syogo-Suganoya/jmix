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

package user_changed

import io.jmix.core.CoreConfiguration
import io.jmix.core.Id
import io.jmix.core.SaveContext
import io.jmix.core.UnconstrainedDataManager
import io.jmix.core.security.SystemAuthenticator
import io.jmix.core.security.UserRepository
import io.jmix.core.security.event.UserDisabledEvent
import io.jmix.core.security.event.UserRemovedEvent
import io.jmix.data.DataConfiguration
import io.jmix.data.PersistenceHints
import io.jmix.eclipselink.EclipselinkConfiguration
import io.jmix.security.SecurityConfiguration
import io.jmix.securitydata.SecurityDataConfiguration
import io.jmix.securitydata.user.AbstractDatabaseUserRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.context.event.EventListener
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ContextConfiguration
import spock.lang.Specification
import test_support.SecurityDataTestConfiguration
import test_support.TestContextInititalizer
import test_support.entity.TestSoftDeletableUser

@ContextConfiguration(
        classes = [CoreConfiguration, DataConfiguration, EclipselinkConfiguration,
                SecurityConfiguration, SecurityDataConfiguration, UserChangedTestConfiguration],
        initializers = [TestContextInititalizer]
)
class UserChangedTest extends Specification {

    @Autowired
    UnconstrainedDataManager dataManager
    @Autowired
    UserEventsTracker events
    @Autowired
    JdbcTemplate jdbcTemplate
    @Autowired
    SystemAuthenticator systemAuthenticator

    def setup() {
        systemAuthenticator.begin()
        events.usernames.clear()
    }

    def cleanup() {
        systemAuthenticator.end()
        jdbcTemplate.update('delete from TEST_SOFT_DELETABLE_USER')
    }

    def "UserDisabledEvent is published when a user is deactivated"() {
        given:
        def user = createUser('john')

        when:
        user.active = false
        dataManager.save(user)

        then:
        events.usernames == ['disabled:john']
    }

    def "a soft-deleted user can be deactivated"() {
        given: 'a removed user and a new one with the same username'
        def user = createUser('john')
        dataManager.remove(user)
        createUser('john')
        events.usernames.clear()

        when:
        def removedUser = loadWithSoftDeleted(user)
        removedUser.active = false
        dataManager.save(new SaveContext().saving(removedUser).setDiscardSaved(true))

        then:
        noExceptionThrown()
        loadWithSoftDeleted(user).active == false

        and: 'the new user is not reported as disabled'
        events.usernames.empty
    }

    private TestSoftDeletableUser createUser(String username) {
        def user = dataManager.create(TestSoftDeletableUser)
        user.username = username
        return dataManager.save(user)
    }

    private TestSoftDeletableUser loadWithSoftDeleted(TestSoftDeletableUser user) {
        return dataManager.load(Id.of(user)).hint(PersistenceHints.SOFT_DELETION, false).one()
    }

    @Configuration
    @Import(SecurityDataTestConfiguration)
    static class UserChangedTestConfiguration {

        @Bean('test_softDeletableUserRepository')
        @Primary
        UserRepository softDeletableUserRepository() {
            return new SoftDeletableUserRepository()
        }

        @Bean
        UserEventsTracker userEventsTracker() {
            return new UserEventsTracker()
        }
    }

    static class SoftDeletableUserRepository extends AbstractDatabaseUserRepository<TestSoftDeletableUser> {
        @Override
        protected Class<TestSoftDeletableUser> getUserClass() {
            return TestSoftDeletableUser
        }
    }

    static class UserEventsTracker {

        List<String> usernames = []

        @EventListener
        void onUserDisabled(UserDisabledEvent event) {
            usernames << 'disabled:' + event.username
        }

        @EventListener
        void onUserRemoved(UserRemovedEvent event) {
            usernames << 'removed:' + event.username
        }
    }
}
