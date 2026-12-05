package com.proyecto.infrastructure.adapter.out.persistence;

import com.proyecto.application.port.out.persistence.UserRepositoryInterface;
import com.proyecto.domain.exception.EmailAlreadyExistsException;
import com.proyecto.domain.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb",
        "spring.datasource.driverClassName=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=password",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"
})
class JpaUserAdapterIntegrationTest {

    @Autowired
    private UserRepositoryInterface userRepositoryInterface;

    @Test
    void save_shouldRejectDuplicateEmailWithDifferentId() {
        String email = "dup-" + UUID.randomUUID() + "@example.com";
        userRepositoryInterface.save(new User(UUID.randomUUID().toString(), "first", email, "hash"));

        User duplicate = new User(UUID.randomUUID().toString(), "second", email, "hash");

        assertThrows(EmailAlreadyExistsException.class, () -> userRepositoryInterface.save(duplicate));
    }
}