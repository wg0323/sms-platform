package com.company.sms.module.batch.job;

import com.company.sms.module.send.mapper.SendRecordMapper;
import com.company.sms.support.DbScripts;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("integration")
@Testcontainers
class BatchSendWorkerIT {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
        .withDatabaseName("sms").withUsername("sms").withPassword("sms123456");

    static DriverManagerDataSource dataSource;
    static JdbcTemplate jdbc;
    static SqlSessionFactory sqlSessionFactory;
    static long recordId;

    @BeforeAll
    static void setUp() {
        dataSource = new DriverManagerDataSource(
            MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        DbScripts.apply(dataSource);
        jdbc = new JdbcTemplate(dataSource);
        jdbc.update("INSERT INTO sms_batch(batch_id, request_id, app_id, template_id, type, " +
                "total_count, accepted_count, rejected_count, status) " +
                "VALUES('B-IT-1', 'r-it-1', 1, 5, 'NOTIFY', 1, 1, 0, 'RUNNING')");
        jdbc.update("INSERT INTO sms_send_record(message_id, request_id, app_id, batch_id, template_id, " +
                "type, phone_enc, phone_mask, phone_hash, params, status) VALUES(" +
                "'M-IT-1', 'B-IT-1-1', 1, 'B-IT-1', 5, 'NOTIFY', 'enc', '138****1234', 'hash', '{}', 'PENDING')");
        recordId = jdbc.queryForObject(
            "SELECT id FROM sms_send_record WHERE message_id = 'M-IT-1'", Long.class);

        Configuration configuration = new Configuration(
            new Environment("it", new JdbcTransactionFactory(), dataSource));
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.addMapper(SendRecordMapper.class);
        sqlSessionFactory = new SqlSessionFactoryBuilder().build(configuration);
    }

    @Test
    void claim_is_exclusive_for_two_workers() throws Exception {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(2, 2, 0, TimeUnit.MILLISECONDS,
            new LinkedBlockingQueue<>());
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> task = () -> {
            start.await();
            try (SqlSession session = sqlSessionFactory.openSession(true)) {
                return session.getMapper(SendRecordMapper.class).claim(recordId);
            }
        };
        try {
            Future<Integer> first = pool.submit(task);
            Future<Integer> second = pool.submit(task);
            start.countDown();
            int updated = first.get(10, TimeUnit.SECONDS) + second.get(10, TimeUnit.SECONDS);
            assertThat(updated).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
        String status = jdbc.queryForObject(
            "SELECT status FROM sms_send_record WHERE id = ?", String.class, recordId);
        assertThat(status).isEqualTo("SENDING");
    }
}
