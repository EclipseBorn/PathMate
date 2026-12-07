package edu.saranathan.pathmate.config;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.postgresql.util.PGobject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.sql.Array;
import java.sql.SQLException;

@Configuration
public class JacksonPgModuleConfig {

    @Bean
    public Module postgresqlJacksonModule() {
        SimpleModule module = new SimpleModule("PostgresqlModule");

        module.addSerializer(Array.class, new JsonSerializer<>() {
            @Override
            public void serialize(Array value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
                try {
                    Object arr = value.getArray();
                    gen.writeObject(arr);
                } catch (SQLException e) {
                    gen.writeNull();
                }
            }
        });

        module.addSerializer(PGobject.class, new JsonSerializer<>() {
            @Override
            public void serialize(PGobject value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
                String raw = value.getValue();
                if (raw == null) {
                    gen.writeNull();
                    return;
                }
                String type = value.getType();
                if ("json".equalsIgnoreCase(type) || "jsonb".equalsIgnoreCase(type)) {
                    ObjectMapper mapper = (ObjectMapper) gen.getCodec();
                    gen.writeTree(mapper.readTree(raw));
                } else {
                    gen.writeString(raw);
                }
            }
        });

        return module;
    }
}
