package com.lsb.portal.leave.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

// One-time upgrade of a leave_db made by the first version of leave-service.
// That version stored the type as an enum in leave_request.type (NOT NULL): VACATION, SICK, OTHER.
// Leave types are now rows (leave_type) and requests point to them with leave_type_code.
// ddl-auto=update adds new columns but never removes old ones, so we move the data and drop the column.
// Runs before LeaveSettingsSeeder; does nothing on a new database.
// (A real project would use Flyway or Liquibase for this.)
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
public class LegacySchemaMigration implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        Integer legacy = jdbc.queryForObject("""
                select count(*) from information_schema.columns
                where lower(table_name) = 'leave_request' and lower(column_name) = 'type'
                """, Integer.class);
        if (legacy == null || legacy == 0) {
            return;
        }
        int moved = jdbc.update("""
                update leave_request set leave_type_code = case type
                    when 'VACATION' then 'ANNUAL_LEAVE'
                    when 'SICK' then 'SICK_LEAVE'
                    else 'WORK_RELATED_LEAVE' end
                where leave_type_code is null
                """);
        // Old requests were whole days, and the old "manager" is level 1 of a one-step approval line
        jdbc.update("update leave_request set start_shift = 'MORNING' where start_shift is null");
        jdbc.update("update leave_request set end_shift = 'AFTERNOON' where end_shift is null");
        jdbc.update("update leave_request set current_level = 1 where current_level is null");
        jdbc.update("update leave_request set current_approver_id = manager_id where status = 'PENDING' and current_approver_id is null");
        jdbc.update("""
                insert into leave_request_approver (leave_id, position, approver_id)
                select id, 0, manager_id from leave_request l
                where manager_id is not null
                  and not exists (select 1 from leave_request_approver a where a.leave_id = l.id)
                """);
        jdbc.execute("alter table leave_request drop column type");
        log.info("Migrated {} leave requests from the old type column to leave_type_code", moved);
    }
}
