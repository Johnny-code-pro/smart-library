package com.library.credit.persistence;

import com.library.credit.bean.CreditLogEntry;
import com.library.credit.bean.ReaderCreditAccount;
import com.library.credit.rule.CreditRule;
import com.library.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class ReaderRepository {
    private static final String SELECT_FIELDS =
            "SELECT reader_id, username, real_name, credit_score, max_borrow, status FROM reader ";

    public ReaderCreditAccount findByUsername(String username) throws SQLException {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     SELECT_FIELDS + "WHERE username = ? LIMIT 1")) {
            statement.setString(1, username);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapReader(resultSet) : null;
            }
        }
    }

    public ReaderCreditAccount findById(int readerId) throws SQLException {
        try (Connection connection = DBUtil.getConnection()) {
            return findById(connection, readerId, false);
        }
    }

    public ReaderCreditAccount findById(Connection connection, int readerId, boolean forUpdate) throws SQLException {
        String sql = SELECT_FIELDS + "WHERE reader_id = ?" + (forUpdate ? " FOR UPDATE" : "");
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapReader(resultSet) : null;
            }
        }
    }

    public int countUnreturnedBorrows(int readerId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM borrow WHERE reader_id = ? AND status IN (0, 2)";
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        }
    }

    public List<CreditLogEntry> findCreditLogs(int readerId) throws SQLException {
        String sql = "SELECT log_id, change_score, before_score, after_score, change_type, reason, ref_id, create_time "
                + "FROM credit_log WHERE reader_id = ? ORDER BY create_time DESC, log_id DESC";
        List<CreditLogEntry> logs = new ArrayList<CreditLogEntry>();
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    CreditLogEntry entry = new CreditLogEntry();
                    entry.setLogId(resultSet.getInt("log_id"));
                    entry.setChangeScore(resultSet.getInt("change_score"));
                    entry.setBeforeScore(resultSet.getInt("before_score"));
                    entry.setAfterScore(resultSet.getInt("after_score"));
                    entry.setChangeType(resultSet.getInt("change_type"));
                    entry.setChangeTypeLabel(CreditRule.changeTypeLabel(entry.getChangeType()));
                    entry.setReason(resultSet.getString("reason"));
                    Integer refId = getNullableInt(resultSet, "ref_id");
                    entry.setRefId(refId);
                    entry.setCreateTime(resultSet.getTimestamp("create_time").toLocalDateTime());
                    logs.add(entry);
                }
            }
        }
        return logs;
    }

    public boolean hasReturnCreditChange(Connection connection, int readerId, int borrowId) throws SQLException {
        String sql = "SELECT 1 FROM credit_log "
                + "WHERE reader_id = ? AND ref_id = ? AND change_type IN (1, 2) LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            statement.setInt(2, borrowId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    public int updateCreditScore(Connection connection, int readerId, int score) throws SQLException {
        String sql = "UPDATE reader SET credit_score = ? WHERE reader_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, score);
            statement.setInt(2, readerId);
            return statement.executeUpdate();
        }
    }

    public int insertCreditLog(Connection connection, int readerId, int changeScore,
                                int beforeScore, int afterScore, int changeType,
                                String reason, Integer refId) throws SQLException {
        String sql = "INSERT INTO credit_log "
                + "(reader_id, change_score, before_score, after_score, change_type, reason, ref_id, operator_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, NULL)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, readerId);
            statement.setInt(2, changeScore);
            statement.setInt(3, beforeScore);
            statement.setInt(4, afterScore);
            statement.setInt(5, changeType);
            statement.setString(6, reason);
            if (refId == null) {
                statement.setNull(7, Types.INTEGER);
            } else {
                statement.setInt(7, refId);
            }
            return statement.executeUpdate();
        }
    }

    private ReaderCreditAccount mapReader(ResultSet resultSet) throws SQLException {
        return new ReaderCreditAccount(
                resultSet.getInt("reader_id"),
                resultSet.getString("username"),
                resultSet.getString("real_name"),
                resultSet.getInt("credit_score"),
                resultSet.getInt("max_borrow"),
                resultSet.getInt("status"));
    }

    private Integer getNullableInt(ResultSet resultSet, String column) throws SQLException {
        int value = resultSet.getInt(column);
        return resultSet.wasNull() ? null : value;
    }
}