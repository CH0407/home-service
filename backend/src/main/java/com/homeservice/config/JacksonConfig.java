package com.homeservice.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ext.javatime.deser.LocalDateTimeDeserializer;
import tools.jackson.databind.ext.javatime.ser.LocalDateTimeSerializer;
import tools.jackson.databind.module.SimpleModule;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * LocalDateTime 序列化统一为 yyyy-MM-dd HH:mm:ss；
 * 反序列化同时兼容该格式与 ISO（yyyy-MM-ddTHH:mm:ss）。
 *
 * <p>Spring Boot 4 默认使用 Jackson 3（tools.jackson），因此这里基于 Jackson 3 的模块 API。</p>
 */
@Configuration
public class JacksonConfig {

    private static final DateTimeFormatter SPACE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Bean
    public JsonMapperBuilderCustomizer localDateTimeCustomizer() {
        SimpleModule module = new SimpleModule("homeservice-javatime");
        module.addSerializer(LocalDateTime.class, new LocalDateTimeSerializer(SPACE_FORMATTER));
        module.addDeserializer(LocalDateTime.class, new FlexibleLocalDateTimeDeserializer());
        return builder -> builder.addModule(module);
    }

    /** 先按 ISO 解析，失败再退回 yyyy-MM-dd HH:mm:ss。 */
    private static final class FlexibleLocalDateTimeDeserializer extends LocalDateTimeDeserializer {

        private FlexibleLocalDateTimeDeserializer() {
            super(SPACE_FORMATTER);
        }

        @Override
        protected LocalDateTime _fromString(JsonParser parser, DeserializationContext context, String value)
                throws JacksonException {
            try {
                return LocalDateTime.parse(value.trim().replace(' ', 'T'));
            } catch (DateTimeParseException ex) {
                return super._fromString(parser, context, value);
            }
        }
    }
}
