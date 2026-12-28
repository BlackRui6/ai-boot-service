package com.example.bootai.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

/**
 * BootAI 工作台数据访问层（注解 SQL，Map 结果集）
 */
@Mapper
public interface BootAiMapper {

    // ===== 仪表盘 =====
    @Select("SELECT top, val, trend, tag, sub FROM bootai_kpi ORDER BY sort")
    List<Map<String, Object>> listKpi();

    @Select("SELECT day, calls, cost FROM bootai_call_trend ORDER BY sort")
    List<Map<String, Object>> listTrend();

    @Select("SELECT name, pct, warn FROM bootai_health ORDER BY sort")
    List<Map<String, Object>> listHealth();

    @Select("SELECT call_time AS t, app, model, status, cls, dur FROM bootai_recent_call ORDER BY sort")
    List<Map<String, Object>> listRecentCall();

    // ===== 能力中心（会话/消息） =====
    @Select("SELECT id, title, tm, active FROM bootai_chat_session ORDER BY sort")
    List<Map<String, Object>> listSessions();

    @Select("SELECT id, role, content, meta FROM bootai_chat_message WHERE session_id = #{sessionId} ORDER BY sort")
    List<Map<String, Object>> listMessages(@Param("sessionId") Long sessionId);

    @Insert("INSERT INTO bootai_chat_message(session_id, role, content, meta, sort) VALUES (#{sessionId}, #{role}, #{content}, #{meta}, #{sort})")
    void insertMessage(@Param("sessionId") Long sessionId, @Param("role") String role,
                       @Param("content") String content, @Param("meta") String meta,
                       @Param("sort") Integer sort);

    @Update("UPDATE bootai_chat_session SET active = CASE WHEN id = #{id} THEN 1 ELSE 0 END")
    void setActiveSession(@Param("id") Long id);

    @Delete("DELETE FROM bootai_chat_message WHERE session_id = #{sessionId}")
    int deleteMessagesBySession(@Param("sessionId") Long sessionId);

    @Delete("DELETE FROM bootai_chat_session WHERE id = #{id}")
    int deleteSession(@Param("id") Long id);

    @Select("SELECT id, title FROM bootai_chat_session ORDER BY sort DESC LIMIT 1")
    Map<String, Object> latestSession();

    @Select("SELECT COUNT(*) AS c FROM bootai_chat_session WHERE id = #{id}")
    int countSession(@Param("id") Long id);

    @Select("SELECT id, title, tm, active FROM bootai_chat_session WHERE id = #{id}")
    Map<String, Object> getSession(@Param("id") Long id);

    @Update("UPDATE bootai_chat_session SET title = #{title} WHERE id = #{id}")
    int updateSessionTitle(@Param("id") Long id, @Param("title") String title);

    @Insert("INSERT INTO bootai_chat_session(title, tm, active, sort) VALUES (#{title}, #{tm}, 1, 99)")
    void insertSession(@Param("title") String title, @Param("tm") String tm);

    @Select("SELECT LAST_INSERT_ID() AS id")
    Long lastInsertId();

    @Select("SELECT MAX(sort) AS m FROM bootai_chat_message WHERE session_id = #{sessionId}")
    Integer maxMessageSort(@Param("sessionId") Long sessionId);

    @Update("UPDATE bootai_chat_message SET sort = #{sort} WHERE id = #{id}")
    void updateMessageSort(@Param("id") Long id, @Param("sort") Integer sort);

    // ===== 资源中心 =====
    @Select("SELECT id, name, col1, col2, col3, col4, col5, col6, status, status_text FROM bootai_resource WHERE res_type = #{type} ORDER BY sort")
    List<Map<String, Object>> listResources(@Param("type") String type);

    @Select("SELECT COUNT(*) AS c FROM bootai_resource WHERE res_type = #{type}")
    int countResources(@Param("type") String type);

    @Insert("INSERT INTO bootai_resource(res_type, name, col1, col2, col3, col4, col5, col6, status, status_text, sort) " +
            "VALUES (#{resType}, #{name}, #{col1}, #{col2}, #{col3}, #{col4}, #{col5}, #{col6}, #{status}, #{statusText}, #{sort})")
    void insertResource(@Param("resType") String resType, @Param("name") String name,
                        @Param("col1") String col1, @Param("col2") String col2,
                        @Param("col3") String col3, @Param("col4") String col4,
                        @Param("col5") String col5, @Param("col6") String col6,
                        @Param("status") String status, @Param("statusText") String statusText,
                        @Param("sort") Integer sort);

    // ===== 应用编排 =====
    @Select("SELECT id, title, node_type, icon, description, detail, pos_left, pos_top FROM bootai_flow_node ORDER BY sort")
    List<Map<String, Object>> listFlowNodes();

    @Select("SELECT COUNT(*) AS c FROM bootai_flow_node WHERE id = #{id}")
    int countFlowNode(@Param("id") Long id);

    @Update("UPDATE bootai_flow_node SET detail = #{detail} WHERE id = #{id}")
    void updateFlowNodeDetail(@Param("id") Long id, @Param("detail") String detail);

    // ===== Agent / Skill =====
    @Select("SELECT id, title, tag, tag_cls, description, meta1, meta2 FROM bootai_agent ORDER BY sort")
    List<Map<String, Object>> listAgents();

    @Select("SELECT id, name, cat, tool, calls, pass_rate FROM bootai_skill ORDER BY sort")
    List<Map<String, Object>> listSkills();

    @Select("SELECT COUNT(*) AS c FROM bootai_agent WHERE tag = '已发布'")
    int countPublishedAgents();

    @Select("SELECT COUNT(*) AS c FROM bootai_agent")
    int countAgents();

    @Select("SELECT COUNT(*) AS c FROM bootai_skill")
    int countSkills();

    @Select("SELECT COUNT(*) AS c FROM bootai_audit WHERE event = '高风险工具确认'")
    int countManualConfirm();

    // ===== 智能数据中心 =====
    @Select("SELECT id, name, dept, docs, vdb, emb, status, status_cls, search_cnt FROM bootai_kb ORDER BY sort")
    List<Map<String, Object>> listKbs();

    @Select("SELECT COUNT(*) AS c FROM bootai_kb")
    int countKbs();

    @Select("SELECT COUNT(DISTINCT dept) AS c FROM bootai_kb")
    int countKbDepts();

    @Select("SELECT COUNT(*) AS c FROM bootai_askdata_example")
    int countAskExamples();

    // ===== 问数示例 =====
    @Select("SELECT question FROM bootai_askdata_example ORDER BY sort")
    List<Map<String, Object>> listAskExamples();

    // ===== 审计 / RBAC / 成本 / 安全策略 =====
    @Select("SELECT id, log_time AS t, operator, event, target, result, cls, trace FROM bootai_audit ORDER BY sort")
    List<Map<String, Object>> listAudit();

    @Insert("INSERT INTO bootai_audit(log_time, operator, event, target, result, cls, trace, sort) " +
            "VALUES (#{logTime}, #{operator}, #{event}, #{target}, #{result}, #{cls}, #{trace}, 99)")
    void insertAudit(@Param("logTime") String logTime, @Param("operator") String operator,
                     @Param("event") String event, @Param("target") String target,
                     @Param("result") String result, @Param("cls") String cls, @Param("trace") String trace);

    @Select("SELECT role, menu, api, scope, tool, users FROM bootai_rbac ORDER BY sort")
    List<Map<String, Object>> listRbac();

    @Select("SELECT dept, calls, in_tok AS inTok, out_tok AS outTok, cache, cost, budget FROM bootai_cost ORDER BY sort")
    List<Map<String, Object>> listCosts();

    @Select("SELECT guard_key AS `key`, title, description AS `desc`, enabled FROM bootai_guard ORDER BY sort")
    List<Map<String, Object>> listGuards();

    @Update("UPDATE bootai_guard SET enabled = #{enabled} WHERE guard_key = #{key}")
    int updateGuard(@Param("key") String key, @Param("enabled") int enabled);

    @Select("SELECT COUNT(*) AS c FROM bootai_guard WHERE guard_key = #{key}")
    int countGuard(@Param("key") String key);
}
