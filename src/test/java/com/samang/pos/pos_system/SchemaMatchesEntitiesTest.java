package com.samang.pos.pos_system;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * The other tests let Hibernate make the tables, but production only runs the Liquibase migrations.
 * This one does the same, then reads every entity, so a column without a migration fails here.
 */
@SpringBootTest(properties = {"spring.liquibase.enabled=true",
        "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.yml",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.datasource.url=jdbc:h2:mem:schema_check;DB_CLOSE_DELAY=-1"})
@ActiveProfiles("dev")
class SchemaMatchesEntitiesTest {
    @Autowired
    private EntityManager entityManager;

    @Test
    void migrationsCreateEveryColumn() {
        entityManager.getMetamodel().getEntities().forEach(entity ->
                assertThatCode(() -> entityManager.createQuery("select e from " + entity.getName() + " e").setMaxResults(1).getResultList())
                        .as(entity.getName()).doesNotThrowAnyException());
    }
}
