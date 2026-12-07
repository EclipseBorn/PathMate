package edu.saranathan.pathmate.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.net.URI;

@Configuration
public class DataSourceConfig {

    @Value("${pathmate.database.url:}")
    private String databaseUrl;

    @Bean
    public DataSource dataSource() {
        String rawUrl = (databaseUrl != null && !databaseUrl.isBlank())
                ? databaseUrl
                : System.getProperty("DATABASE_URL", System.getenv("DATABASE_URL"));

        if (rawUrl == null || rawUrl.isBlank()) {
            throw new IllegalStateException("DATABASE_URL is not configured. Please set DATABASE_URL in environment or .env.");
        }

        HikariConfig config = new HikariConfig();
        config.setDriverClassName("org.postgresql.Driver");
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setIdleTimeout(30_000);
        config.setConnectionTimeout(15_000);
        config.setPoolName("PathMateHikariPool");

        if (rawUrl.startsWith("jdbc:")) {
            config.setJdbcUrl(rawUrl);
        } else {
            String normalized = rawUrl.replaceFirst("^postgres://", "postgresql://");
            URI uri = URI.create(normalized);
            String userInfo = uri.getUserInfo();
            if (userInfo != null && userInfo.contains(":")) {
                String[] parts = userInfo.split(":", 2);
                config.setUsername(parts[0]);
                config.setPassword(parts[1]);
            }
            int port = uri.getPort() > 0 ? uri.getPort() : 5432;
            String host = uri.getHost();
            String path = uri.getPath();
            String query = uri.getQuery();
            StringBuilder jdbc = new StringBuilder("jdbc:postgresql://")
                    .append(host).append(":").append(port).append(path);

            boolean isLocal = "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host);
            if (!isLocal) {
                jdbc.append(query != null && !query.isBlank() ? "?" + query + "&sslmode=require" : "?sslmode=require");
            } else if (query != null && !query.isBlank()) {
                jdbc.append("?").append(query);
            }
            config.setJdbcUrl(jdbc.toString());
        }

        return new HikariDataSource(config);
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }
}
