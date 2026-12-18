package com.jobSifarish.configuration;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/**
 * Stops the application (and every test) before it connects, when it is <b>not</b> running with the
 * {@code prod} profile and the database is not on this computer. Development and tests use a local
 * database; the production database is only for the server.
 *
 * <p>Allowed outside prod: {@code localhost}, {@code 127.0.0.1}, {@code ::1}, and in-memory H2. For a rare
 * deliberate exception (for example a database in a local Docker network), set {@code APP_DB_ALLOW_REMOTE=true}.
 * Registered in {@code META-INF/spring.factories}; runs after the configuration (including {@code .env}) is loaded.
 */
public class LocalDatabaseGuard implements EnvironmentPostProcessor {

    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "::1", "0:0:0:0:0:0:0:1");

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication application) {
        boolean prod = Arrays.stream(env.getActiveProfiles()).anyMatch(p -> p.equalsIgnoreCase("prod"));
        if (prod || "true".equalsIgnoreCase(env.getProperty("APP_DB_ALLOW_REMOTE"))) {
            return;
        }
        String url;
        try {
            url = env.getProperty("spring.datasource.url");
        } catch (IllegalArgumentException unresolved) {
            return; // the datasource itself will report the missing setting
        }
        String host = hostOf(url);
        if (host != null && !LOCAL_HOSTS.contains(host)) {
            throw new IllegalStateException("Refusing to start: the database host '" + host + "' is not on this computer. "
                    + "Outside the prod profile only a local database is allowed (the production database is for the server only). "
                    + "Point DB_URL / SPRING_DATASOURCE_URL at localhost, e.g. jdbc:postgresql://localhost:5432/jobsifarish_dev.");
        }
    }

    /**
     * The host a JDBC URL connects to, lower-cased, or null when there is none to check (no URL, in-memory H2,
     * or a format this guard does not know). With several hosts, the first one that is not local.
     */
    static String hostOf(String url) {
        if (url == null || url.isBlank()) return null;
        String u = url.trim().toLowerCase(Locale.ROOT);
        if (u.startsWith("jdbc:h2:")) return null;
        int start = u.indexOf("//");
        if (start < 0) return null;
        String rest = u.substring(start + 2);
        int end = rest.length();
        for (char c : new char[]{'/', '?', ';'}) {
            int i = rest.indexOf(c);
            if (i >= 0 && i < end) end = i;
        }
        String hosts = rest.substring(0, end);
        int at = hosts.lastIndexOf('@');
        if (at >= 0) hosts = hosts.substring(at + 1);
        String firstHost = null;
        for (String hp : hosts.split(",")) {
            String host = stripPort(hp.trim());
            if (host.isEmpty()) continue;
            if (firstHost == null) firstHost = host;
            if (!LOCAL_HOSTS.contains(host)) return host;
        }
        return firstHost;
    }

    private static String stripPort(String hostPort) {
        if (hostPort.startsWith("[")) { // [::1]:5432
            int close = hostPort.indexOf(']');
            return close > 0 ? hostPort.substring(1, close) : hostPort;
        }
        int colon = hostPort.indexOf(':');
        return colon >= 0 && hostPort.indexOf(':', colon + 1) < 0 ? hostPort.substring(0, colon) : hostPort;
    }
}
