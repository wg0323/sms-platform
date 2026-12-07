package com.company.sms.support;

import com.company.sms.support.DbScripts;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("integration")
@Testcontainers
class SchemaScriptIT {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
        .withDatabaseName("sms").withUsername("sms").withPassword("sms123456");

    @Test
    void manual_scripts_create_expected_schema() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
            MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        DbScripts.apply(dataSource);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        List<String> tables = jdbc.queryForList(
            "select table_name from information_schema.tables where table_schema = database()", String.class);
        assertThat(tables).contains("sys_user", "sms_app", "sms_template", "sms_channel",
            "sms_template_channel", "sms_batch", "sms_send_record", "sms_verify_record",
            "sms_blacklist", "sms_daily_stat", "shedlock");
        String appKeyType = jdbc.queryForObject(
            "select column_type from information_schema.columns " +
                "where table_schema = database() and table_name = 'sms_app' and column_name = 'app_key'",
            String.class);
        assertThat(appKeyType).isEqualTo("varchar(64)");
        List<String> recordColumns = jdbc.queryForList(
            "select column_name from information_schema.columns " +
                "where table_schema = database() and table_name = 'sms_send_record'", String.class);
        assertThat(recordColumns).contains("create_time", "update_time").doesNotContain("created_at");
    }
}
