package com.sixdegrees.repository.file;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class DatabaseFileReferences implements FileReferences {
    private final JdbcTemplate jdbc;

    @Override
    public boolean exists(long fileId) {
        List<String> tables = jdbc.queryForList(
                "SELECT LOWER(table_name) FROM information_schema.tables " +
                "WHERE table_schema = SCHEMA() AND LOWER(table_name) IN " +
                "('tb_transaction_info','tb_comment_info','tb_file_tag')", String.class);
        // No soft-delete predicate: even hidden comments keep their FK.
        return (tables.contains("tb_transaction_info") && referenced("tb_transaction_info", fileId))
                || (tables.contains("tb_comment_info") && referenced("tb_comment_info", fileId))
                || (tables.contains("tb_file_tag") && referenced("tb_file_tag", fileId));
    }

    private boolean referenced(String table, long fileId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM " + table + " WHERE file_id=?)", Boolean.class, fileId));
    }
}
