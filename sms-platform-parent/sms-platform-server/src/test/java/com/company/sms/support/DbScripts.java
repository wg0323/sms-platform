package com.company.sms.support;

import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

/**
 * 测试专用：按人工执行顺序应用 docs/db/ 下的建表脚本（应用运行时不执行任何 DDL）。
 */
public final class DbScripts {

    private DbScripts() {
    }

    public static void apply(DataSource dataSource) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.addScript(new FileSystemResource("../../docs/db/V1__init.sql"));
        populator.addScript(new FileSystemResource("../../docs/db/V2__widen_app_key.sql"));
        populator.addScript(new FileSystemResource("../../docs/db/V3__spec_alignment.sql"));
        populator.execute(dataSource);
    }
}
