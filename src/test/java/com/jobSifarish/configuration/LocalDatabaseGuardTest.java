package com.jobSifarish.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalDatabaseGuardTest {

    private final LocalDatabaseGuard guard = new LocalDatabaseGuard();

    private MockEnvironment env(String url, String... profiles) {
        MockEnvironment env = new MockEnvironment().withProperty("spring.datasource.url", url);
        env.setActiveProfiles(profiles);
        return env;
    }

    @Test
    void hostOf_readsTheHostOfCommonUrls() {
        assertThat(LocalDatabaseGuard.hostOf("jdbc:postgresql://localhost:5432/jobsifarish_dev")).isEqualTo("localhost");
        assertThat(LocalDatabaseGuard.hostOf("jdbc:postgresql://203.0.113.7:5432/JobSifarishDev")).isEqualTo("203.0.113.7");
        assertThat(LocalDatabaseGuard.hostOf("jdbc:postgresql://DB.Example.com/app?ssl=true")).isEqualTo("db.example.com");
        assertThat(LocalDatabaseGuard.hostOf("jdbc:postgresql://[::1]:5432/app")).isEqualTo("::1");
        assertThat(LocalDatabaseGuard.hostOf("jdbc:postgresql://localhost:5432,10.0.0.5:5432/app")).isEqualTo("10.0.0.5");
        assertThat(LocalDatabaseGuard.hostOf("jdbc:mysql://user:pw@127.0.0.1:3306/app")).isEqualTo("127.0.0.1");
        assertThat(LocalDatabaseGuard.hostOf("jdbc:h2:mem:testdb")).isNull();
        assertThat(LocalDatabaseGuard.hostOf(null)).isNull();
    }

    @Test
    void localDatabases_areAllowed() {
        assertThatCode(() -> guard.postProcessEnvironment(env("jdbc:postgresql://localhost:5432/jobsifarish_dev", "dev", "postgres"),
                new SpringApplication())).doesNotThrowAnyException();
        assertThatCode(() -> guard.postProcessEnvironment(env("jdbc:postgresql://127.0.0.1/x", "dev"), new SpringApplication()))
                .doesNotThrowAnyException();
        assertThatCode(() -> guard.postProcessEnvironment(env("jdbc:h2:mem:test", "test"), new SpringApplication()))
                .doesNotThrowAnyException();
    }

    @Test
    void aRemoteDatabase_isRefusedOutsideProd() {
        assertThatThrownBy(() -> guard.postProcessEnvironment(env("jdbc:postgresql://203.0.113.7:5432/JobSifarishDev", "dev", "postgres"),
                new SpringApplication()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("203.0.113.7")
                .hasMessageContaining("only a local database");
    }

    @Test
    void prodProfile_andExplicitOverride_areNotChecked() {
        assertThatCode(() -> guard.postProcessEnvironment(env("jdbc:postgresql://203.0.113.7/x", "prod", "postgres"),
                new SpringApplication())).doesNotThrowAnyException();
        MockEnvironment allowed = env("jdbc:postgresql://db-container/x", "dev");
        allowed.setProperty("APP_DB_ALLOW_REMOTE", "true");
        assertThatCode(() -> guard.postProcessEnvironment(allowed, new SpringApplication())).doesNotThrowAnyException();
    }
}
