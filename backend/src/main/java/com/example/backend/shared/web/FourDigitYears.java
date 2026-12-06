package com.example.backend.shared.web;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.DeserializationConfig;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.ValueDeserializerModifier;
import tools.jackson.databind.deser.std.DelegatingDeserializer;
import tools.jackson.databind.module.SimpleModule;

@Configuration
class FourDigitYears implements WebMvcConfigurer {

    static final int FIRST_YEAR = 1;
    static final int LAST_YEAR = 9999;
    private static final String MESSAGE = "a date has a year from " + FIRST_YEAR + " to " + LAST_YEAR;

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addFormatterForFieldType(
                LocalDate.class, (date, locale) -> date.toString(), (text, locale) -> checked(LocalDate.parse(text)));
        registry.addFormatterForFieldType(
                Instant.class, (instant, locale) -> instant.toString(), (text, locale) -> checked(Instant.parse(text)));
    }

    @Bean
    SimpleModule fourDigitYearsInBodies() {
        SimpleModule module = new SimpleModule();
        module.setDeserializerModifier(new ValueDeserializerModifier() {
            @Override
            public ValueDeserializer<?> modifyDeserializer(
                    DeserializationConfig config, BeanDescription.Supplier description, ValueDeserializer<?> found) {
                Class<?> type = description.getBeanClass();
                return type == LocalDate.class || type == Instant.class ? new Checked(found) : found;
            }
        });
        return module;
    }

    static LocalDate checked(LocalDate date) {
        if (date.getYear() < FIRST_YEAR || date.getYear() > LAST_YEAR) {
            throw new IllegalArgumentException(MESSAGE);
        }
        return date;
    }

    static Instant checked(Instant instant) {
        checked(LocalDate.ofInstant(instant, ZoneOffset.UTC));
        return instant;
    }

    private static final class Checked extends DelegatingDeserializer {

        Checked(ValueDeserializer<?> delegatee) {
            super(delegatee);
        }

        @Override
        protected ValueDeserializer<?> newDelegatingInstance(ValueDeserializer<?> delegatee) {
            return new Checked(delegatee);
        }

        @Override
        public Object deserialize(JsonParser parser, DeserializationContext context) {
            Object value = super.deserialize(parser, context);
            try {
                return switch (value) {
                    case LocalDate date -> checked(date);
                    case Instant instant -> checked(instant);
                    default -> value;
                };
            } catch (IllegalArgumentException rejected) {
                throw context.weirdStringException(parser.getString(), value.getClass(), MESSAGE);
            }
        }
    }
}
