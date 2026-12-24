package com.example.auth.controller;

import com.example.auth.util.JwtUtil;
import com.example.common.BusinessException;
import com.example.common.Result;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

/**
 * 数据表管理（只读）——仅超级管理员可用
 * 展示系统涉及的三个业务库：auth_db、account_db、book_db 中的全部表
 *   GET /auth/table/list                       全部表（含所属库）
 *   GET /auth/table/{schema}/{table}/columns   表字段结构
 *   GET /auth/table/{schema}/{table}/rows      表数据（分页）
 * 不允许任何新增/修改/删除操作。
 */
@RestController
@RequestMapping("/auth/table")
public class TableController {

    /** 系统涉及的数据库（只展示这些库） */
    private static final List<String> ALLOWED_SCHEMAS = Arrays.asList("auth_db", "account_db", "book_db");

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JwtUtil jwtUtil;

    // ---------------- 表清单（跨库） ----------------
    @GetMapping("/list")
    public Result<List<Map<String, Object>>> listTables(
            @RequestHeader(value = "Authorization", required = false) String auth) {
        requireSuperAdmin(auth);
        List<Map<String, Object>> tables = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT TABLE_SCHEMA, TABLE_NAME, TABLE_COMMENT FROM information_schema.TABLES "
                             + "WHERE TABLE_SCHEMA IN (?, ?, ?) ORDER BY TABLE_SCHEMA, TABLE_NAME")) {
            ps.setString(1, ALLOWED_SCHEMAS.get(0));
            ps.setString(2, ALLOWED_SCHEMAS.get(1));
            ps.setString(3, ALLOWED_SCHEMAS.get(2));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> t = new LinkedHashMap<>();
                    t.put("schema", rs.getString("TABLE_SCHEMA"));
                    t.put("name", rs.getString("TABLE_NAME"));
                    t.put("comment", rs.getString("TABLE_COMMENT"));
                    t.put("key", rs.getString("TABLE_SCHEMA") + "." + rs.getString("TABLE_NAME"));
                    tables.add(t);
                }
            }
        } catch (SQLException e) {
            throw new BusinessException("查询表清单失败: " + e.getMessage());
        }
        return Result.success(tables);
    }

    // ---------------- 表字段 ----------------
    @GetMapping("/{schema}/{table}/columns")
    public Result<List<Map<String, Object>>> columns(
            @RequestHeader(value = "Authorization", required = false) String auth,
            @PathVariable String schema,
            @PathVariable String table) {
        requireSuperAdmin(auth);
        String safeSchema = validateSchema(schema);
        String safeTable = validateTable(table);
        List<Map<String, Object>> cols = fetchColumns(safeSchema, safeTable);
        return Result.success(cols);
    }

    // ---------------- 表数据（分页，只读） ----------------
    @GetMapping("/{schema}/{table}/rows")
    public Result<Map<String, Object>> rows(
            @RequestHeader(value = "Authorization", required = false) String auth,
            @PathVariable String schema,
            @PathVariable String table,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireSuperAdmin(auth);
        String safeSchema = validateSchema(schema);
        String safeTable = validateTable(table);
        if (page < 1) page = 1;
        if (size < 1) size = 1;
        if (size > 200) size = 200;

        List<Map<String, Object>> cols = fetchColumns(safeSchema, safeTable);
        String pk = cols.stream().filter(c -> Boolean.TRUE.equals(c.get("primaryKey")))
                .map(c -> (String) c.get("name")).findFirst().orElse(null);

        Map<String, Object> data = new LinkedHashMap<>();
        String fullTable = "`" + safeSchema + "`.`" + safeTable + "`";
        try (Connection conn = dataSource.getConnection()) {
            int total;
            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM " + fullTable);
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                total = rs.getInt(1);
            }
            List<Map<String, Object>> list = new ArrayList<>();
            String orderBy = pk != null ? " ORDER BY `" + pk + "` ASC" : "";
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT * FROM " + fullTable + orderBy + " LIMIT ? OFFSET ?")) {
                ps.setInt(1, size);
                ps.setInt(2, (page - 1) * size);
                try (ResultSet rs = ps.executeQuery()) {
                    ResultSetMetaData md = rs.getMetaData();
                    int count = md.getColumnCount();
                    while (rs.next()) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        for (int i = 1; i <= count; i++) {
                            row.put(md.getColumnName(i), rs.getObject(i));
                        }
                        list.add(row);
                    }
                }
            }
            data.put("columns", cols);
            data.put("primaryKey", pk);
            data.put("rows", list);
            data.put("total", total);
            data.put("page", page);
            data.put("size", size);
        } catch (SQLException e) {
            throw new BusinessException("查询数据失败: " + e.getMessage());
        }
        return Result.success(data);
    }

    // ---------------- 辅助 ----------------

    /** 库名校验：必须是允许的系统库之一 */
    private String validateSchema(String schema) {
        if (schema == null || !ALLOWED_SCHEMAS.contains(schema)) {
            throw new BusinessException("不允许访问的数据库: " + schema);
        }
        return schema;
    }

    /** 表名校验：只允许字母数字下划线 */
    private String validateTable(String table) {
        if (table == null || !table.matches("[A-Za-z0-9_]+")) {
            throw new BusinessException("非法的表名");
        }
        return table;
    }

    private List<Map<String, Object>> fetchColumns(String schema, String safeTable) {
        List<Map<String, Object>> cols = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT COLUMN_NAME, DATA_TYPE, COLUMN_KEY, IS_NULLABLE, COLUMN_DEFAULT, EXTRA, COLUMN_COMMENT "
                             + "FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? "
                             + "ORDER BY ORDINAL_POSITION")) {
            ps.setString(1, schema);
            ps.setString(2, safeTable);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> c = new LinkedHashMap<>();
                    c.put("name", rs.getString("COLUMN_NAME"));
                    c.put("type", rs.getString("DATA_TYPE"));
                    c.put("key", rs.getString("COLUMN_KEY"));
                    c.put("nullable", "YES".equals(rs.getString("IS_NULLABLE")));
                    c.put("default", rs.getString("COLUMN_DEFAULT"));
                    c.put("extra", rs.getString("EXTRA"));
                    c.put("comment", rs.getString("COLUMN_COMMENT"));
                    c.put("primaryKey", "PRI".equals(rs.getString("COLUMN_KEY")));
                    c.put("autoIncrement", rs.getString("EXTRA") != null && rs.getString("EXTRA").contains("auto_increment"));
                    cols.add(c);
                }
            }
        } catch (SQLException e) {
            throw new BusinessException("查询字段失败: " + e.getMessage());
        }
        if (cols.isEmpty()) {
            throw new BusinessException("表不存在: " + schema + "." + safeTable);
        }
        return cols;
    }

    private void requireSuperAdmin(String auth) {
        if (auth == null || !auth.startsWith("Bearer ")) {
            throw new BusinessException("未登录");
        }
        try {
            Claims claims = jwtUtil.parse(auth.substring(7));
            String role = claims.get("role", String.class);
            if (!"super_admin".equals(role)) {
                throw new BusinessException("无权限：该操作仅超级管理员可执行");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("token 无效或已过期");
        }
    }
}
