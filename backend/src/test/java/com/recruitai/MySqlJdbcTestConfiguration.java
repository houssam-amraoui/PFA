package com.recruitai;

import java.util.Arrays;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

@TestConfiguration(proxyBeanMethods = false)
public class MySqlJdbcTestConfiguration {
    @Bean
    @Primary
    JdbcTemplate mysqlJdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource) {
            @Override
            public int update(String sql, Object... args) {
                return super.update(sql, uuidStrings(args));
            }

            @Override
            public <T> T queryForObject(String sql, Class<T> requiredType, Object... args) {
                return super.queryForObject(sql, requiredType, uuidStrings(args));
            }

            private Object[] uuidStrings(Object[] args) {
                return Arrays.stream(args)
                        .map(value -> value instanceof UUID uuid ? uuid.toString() : value)
                        .toArray();
            }
        };
    }
}
