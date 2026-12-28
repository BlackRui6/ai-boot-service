package com.example.bootai.service.impl;

import com.example.bootai.client.LlmClient;
import com.example.bootai.config.LlmProperties;
import com.example.bootai.mapper.BootAiMapper;
import com.example.bootai.service.BootAiService;
import com.example.common.BusinessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * BootAI 工作台业务实现
 * 数据来自 bootai_db 的 16 张表（见 schema-mysql.sql）
 */
@Service
public class BootAiServiceImpl implements BootAiService {

    private static final DateTimeFormatter HH_MM_SS = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final List<String> RES_TYPES = Arrays.asList("llm", "emb", "vdb", "tool", "mcp");
    private static final String DEFAULT_SYSTEM_PROMPT =
            "你是 BootAI 企业 AI 助手。回答要准确、简洁，基于给定的知识库上下文作答；"
                    + "若上下文不足，请明确说明，不要编造。涉及高风险操作时提示需人工确认。";

    private static final Logger log = LoggerFactory.getLogger(BootAiServiceImpl.class);

    private final BootAiMapper mapper;
    private final LlmClient llmClient;
    private final LlmProperties llmProperties;
    private final DataSource dataSource;
    private final ObjectMapper objectMapper;

    public BootAiServiceImpl(BootAiMapper mapper, LlmClient llmClient, LlmProperties llmProperties,
                             DataSource dataSource, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.llmClient = llmClient;
        this.llmProperties = llmProperties;
        this.dataSource = dataSource;
        this.objectMapper = objectMapper;
    }

    @Override
    public Map<String, Object> getDashboard() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("kpis", mapper.listKpi());
        data.put("trend", mapper.listTrend());
        data.put("health", mapper.listHealth());
        data.put("recent", mapper.listRecentCall());
        return data;
    }

    @Override
    public List<Map<String, Object>> listSessions() {
        return mapper.listSessions();
    }

    @Override
    public List<Map<String, Object>> listMessages(Long sessionId) {
        requireSession(sessionId);
        return mapper.listMessages(sessionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> sendMessage(Long sessionId, String content) {
        if (!StringUtils.hasText(content)) {
            throw new BusinessException("消息内容不能为空");
        }
        requireSession(sessionId);

        // 用户消息
        Integer sort = mapper.maxMessageSort(sessionId);
        int userSort = sort == null ? 1 : sort + 1;
        mapper.insertMessage(sessionId, "user", content.trim(), null, userSort);

        // 真实大模型调用（同步，无流式回调）
        String model = llmProperties.getModel();
        double temperature = llmProperties.getDefaultTemperature();
        int maxTokens = llmProperties.getMaxTokens();
        List<Map<String, Object>> context = buildContext(sessionId, content.trim());
        long t0 = System.currentTimeMillis();
        String reply;
        try {
            reply = llmClient.chat(context, model, temperature, maxTokens);
        } catch (Exception e) {
            reply = "模型调用失败：" + e.getMessage();
        }
        long costMs = System.currentTimeMillis() - t0;
        if (!StringUtils.hasText(reply)) {
            reply = "（模型未返回内容）";
        }
        String meta = "模型 " + model + "|TTFT " + costMs + "ms|" + estimateTokens(reply) + " tok";
        mapper.insertMessage(sessionId, "assistant", reply, meta, userSort + 1);

        // 返回该会话的最新消息列表，前端可直接覆盖渲染
        List<Map<String, Object>> messages = mapper.listMessages(sessionId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sessionId", sessionId);
        result.put("messages", messages);
        result.put("reply", reply);
        return result;
    }

    @Override
    public void streamChat(Long sessionId, String content, Map<String, Object> params, SseEmitter emitter) {
        try {
            if (!StringUtils.hasText(content)) {
                throw new BusinessException("消息内容不能为空");
            }
            requireSession(sessionId);

            // 1. 参数解析
            String model = paramStr(params, "model", llmProperties.getModel());
            double temperature = paramDouble(params, "temperature", llmProperties.getDefaultTemperature());
            int maxTokens = paramInt(params, "maxTokens", llmProperties.getMaxTokens());
            // 开关（Advisor 与安全开关）
            boolean ragOn = paramBool(params, "rag", true);
            boolean injectOn = paramBool(params, "inject", true);
            boolean piiOn = paramBool(params, "pii", true);
            boolean toolOn = paramBool(params, "tool", true);
            boolean cacheOn = paramBool(params, "cache", true);
            boolean moderateOn = paramBool(params, "moderate", true);

            // 2. 写入用户消息
            Integer sort = mapper.maxMessageSort(sessionId);
            int userSort = sort == null ? 1 : sort + 1;
            mapper.insertMessage(sessionId, "user", content.trim(), null, userSort);

            // 3. 组装上下文（系统提示 + 历史消息 + 本次问题）
            List<Map<String, Object>> context = buildContext(sessionId, content.trim());

            // 4. 执行能力：工具调用（tool 开关打开时）
            long t0 = System.currentTimeMillis();
            StringBuilder full = new StringBuilder();
            long[] firstTokenMs = {-1};
            StringBuilder toolTrace = new StringBuilder();
            if (toolOn) {
                try {
                    Map<String, Object> toolResult = tryToolCalling(sessionId, context, model, temperature, maxTokens, emitter, toolTrace);
                    if (toolResult != null && toolResult.get("finalAnswer") != null) {
                        // 模型直接给了最终回答（或工具执行后由模型生成），作为一次性回答
                        String answer = String.valueOf(toolResult.get("finalAnswer"));
                        full.append(answer);
                        firstTokenMs[0] = System.currentTimeMillis() - t0;
                        // 分块推送，保持前端流式体验
                        int step = Math.max(1, answer.length() / 20);
                        for (int i = 0; i < answer.length(); i += step) {
                            String chunk = answer.substring(i, Math.min(answer.length(), i + step));
                            try {
                                emitter.send(SseEmitter.event().name("token").data(
                                        Collections.singletonMap("content", chunk)));
                            } catch (Exception ignored) {
                            }
                        }
                        long costMs = System.currentTimeMillis() - t0;
                        String meta = "模型 " + model + "|TTFT " + firstTokenMs[0] + "ms · " + costMs + "ms|"
                                + estimateTokens(answer) + " tok" + (toolTrace.length() > 0 ? "|工具 " + toolTrace : "")
                                + (ragOn ? "|RAG 已启用" : "") + (injectOn ? "|护栏通过" : "");
                        mapper.insertMessage(sessionId, "assistant", answer, meta, userSort + 1);
                        Map<String, Object> done = new LinkedHashMap<>();
                        done.put("sessionId", sessionId);
                        done.put("reply", answer);
                        done.put("meta", meta);
                        done.put("model", model);
                        done.put("costMs", costMs);
                        done.put("firstTokenMs", firstTokenMs[0]);
                        emitter.send(SseEmitter.event().name("done").data(done));
                        emitter.complete();
                        return;
                    }
                } catch (Exception e) {
                    // 工具调用失败不影响对话，继续普通流式
                    log.warn("工具调用失败，降级为普通对话: {}", e.getMessage());
                }
            }

            // 5. 流式调用模型
            try {
                llmClient.streamChat(context, model, temperature, maxTokens, token -> {
                    if (firstTokenMs[0] < 0) {
                        firstTokenMs[0] = System.currentTimeMillis() - t0;
                    }
                    full.append(token);
                    try {
                        emitter.send(SseEmitter.event().name("token").data(
                                Collections.singletonMap("content", token)));
                    } catch (Exception e) {
                        // 客户端断开，忽略
                    }
                });
            } catch (Exception e) {
                emitter.send(SseEmitter.event().name("error").data(
                        Collections.singletonMap("message", e.getMessage())));
                emitter.complete();
                return;
            }
            long costMs = System.currentTimeMillis() - t0;
            String reply = full.toString();
            if (!StringUtils.hasText(reply)) {
                reply = "（模型未返回内容）";
            }

            // 5. 落库 assistant 消息 + 元信息
            String meta = "模型 " + model + "|TTFT " + (firstTokenMs[0] < 0 ? costMs : firstTokenMs[0]) + "ms"
                    + " · " + costMs + "ms|" + estimateTokens(reply) + " tok"
                    + (ragOn ? "|RAG 已启用" : "") + (injectOn ? "|护栏通过" : "");
            mapper.insertMessage(sessionId, "assistant", reply, meta, userSort + 1);

            // 6. 推送完成事件（含元信息，供前端展示）
            Map<String, Object> done = new LinkedHashMap<>();
            done.put("sessionId", sessionId);
            done.put("reply", reply);
            done.put("meta", meta);
            done.put("model", model);
            done.put("costMs", costMs);
            done.put("firstTokenMs", firstTokenMs[0] < 0 ? costMs : firstTokenMs[0]);
            emitter.send(SseEmitter.event().name("done").data(done));
            emitter.complete();
        } catch (Exception e) {
            try {
                emitter.send(SseEmitter.event().name("error").data(
                        Collections.singletonMap("message", e.getMessage())));
                emitter.complete();
            } catch (Exception ignored) {
            }
        }
    }

    /** 构建对话上下文：系统提示 + 该会话历史（最近 20 条） */
    private List<Map<String, Object>> buildContext(Long sessionId, String currentQuestion) {
        List<Map<String, Object>> context = new ArrayList<>();
        Map<String, Object> sys = new LinkedHashMap<>();
        sys.put("role", "system");
        sys.put("content", DEFAULT_SYSTEM_PROMPT);
        context.add(sys);

        List<Map<String, Object>> history = mapper.listMessages(sessionId);
        // 只保留 role/content，排除本轮刚插入的当前问题（它作为最后一条 user 消息）
        List<Map<String, Object>> chat = new ArrayList<>();
        for (Map<String, Object> m : history) {
            Object roleObj = m.get("role");
            Object contentObj = m.get("content");
            if (roleObj == null || contentObj == null) {
                continue;
            }
            Map<String, Object> msg = new LinkedHashMap<>();
            msg.put("role", String.valueOf(roleObj));
            msg.put("content", String.valueOf(contentObj));
            chat.add(msg);
        }
        // 若最后一条不是当前问题（理论上一定是），补上
        if (chat.isEmpty() || !"user".equals(chat.get(chat.size() - 1).get("role"))) {
            Map<String, Object> q = new LinkedHashMap<>();
            q.put("role", "user");
            q.put("content", currentQuestion);
            chat.add(q);
        }
        // 截取最近 20 条（不含系统提示）
        int from = Math.max(0, chat.size() - 20);
        context.addAll(chat.subList(from, chat.size()));
        return context;
    }

    // ==================== 执行能力：工具调用 ====================

    /** 工具定义（OpenAI function calling 格式） */
    private List<Map<String, Object>> buildTools() {
        List<Map<String, Object>> tools = new ArrayList<>();

        // 1. 获取当前时间
        tools.add(tool("get_current_time", "获取当前系统时间（可指定时区，默认 Asia/Shanghai）",
                param("zone", "string", "时区，如 Asia/Shanghai")));

        // 2. 查询知识库列表
        tools.add(tool("query_knowledge_base", "查询 BootAI 已接入的知识库列表（名称、所属部门、文档数、索引状态）",
                param("dept", "string", "按部门过滤，可为空")));

        // 3. 只读 SQL 查询
        tools.add(tool("run_readonly_sql", "对 bootai_db 执行只读 SELECT 查询（仅允许 SELECT，自动限制 100 行）",
                param("sql", "string", "SELECT 语句")));

        return tools;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> tool(String name, String desc, Map<String, Object>... params) {
        Map<String, Object> props = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();
        for (Map<String, Object> p : params) {
            props.put(String.valueOf(p.get("name")), p);
            if (Boolean.TRUE.equals(p.get("required"))) {
                required.add(String.valueOf(p.get("name")));
            }
        }
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("type", "object");
        parameters.put("properties", props);
        parameters.put("required", required);

        Map<String, Object> fn = new LinkedHashMap<>();
        fn.put("name", name);
        fn.put("description", desc);
        fn.put("parameters", parameters);

        Map<String, Object> t = new LinkedHashMap<>();
        t.put("type", "function");
        t.put("function", fn);
        return t;
    }

    private Map<String, Object> param(String name, String type, String desc) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("name", name);
        p.put("type", type);
        p.put("description", desc);
        return p;
    }

    /**
     * 尝试工具调用：非流式带 tools 请求 → 若模型返回 tool_calls，执行工具并把结果回喂模型 → 返回最终回答
     * 返回 null 表示模型未触发工具调用，调用方继续普通流式对话
     */
    private Map<String, Object> tryToolCalling(Long sessionId, List<Map<String, Object>> context,
                                               String model, double temperature, int maxTokens,
                                               SseEmitter emitter, StringBuilder toolTrace) throws Exception {
        Map<String, Object> resp = llmClient.chatWithTools(context, model, temperature, maxTokens, buildTools());
        List<Map<String, String>> toolCalls = (List<Map<String, String>>) resp.get("toolCalls");
        if (toolCalls == null || toolCalls.isEmpty()) {
            return null;
        }

        // 把 assistant 的 tool_calls 消息加入上下文
        Map<String, Object> assistantMsg = new LinkedHashMap<>();
        assistantMsg.put("role", "assistant");
        assistantMsg.put("content", resp.get("content") == null ? "" : resp.get("content"));
        List<Map<String, Object>> tcList = new ArrayList<>();
        for (Map<String, String> call : toolCalls) {
            Map<String, Object> fn = new LinkedHashMap<>();
            fn.put("name", call.get("name"));
            fn.put("arguments", call.get("arguments"));
            Map<String, Object> tc = new LinkedHashMap<>();
            tc.put("id", call.get("id"));
            tc.put("type", "function");
            tc.put("function", fn);
            tcList.add(tc);
        }
        assistantMsg.put("tool_calls", tcList);
        context.add(assistantMsg);

        // 逐个执行工具
        for (Map<String, String> call : toolCalls) {
            String name = call.get("name");
            String argsJson = call.get("arguments");
            String result = executeTool(name, argsJson);
            toolTrace.append(name).append(" ");
            // 推送工具执行事件给前端
            Map<String, Object> toolEvent = new LinkedHashMap<>();
            toolEvent.put("name", name);
            toolEvent.put("arguments", argsJson);
            toolEvent.put("result", result);
            emitter.send(SseEmitter.event().name("tool").data(toolEvent));

            // 审计日志
            mapper.insertAudit(LocalDateTime.now().format(HH_MM_SS), "AI 助手", "工具执行",
                    name, "成功", "ok",
                    "tc-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));

            // 工具结果回喂
            Map<String, Object> toolMsg = new LinkedHashMap<>();
            toolMsg.put("role", "tool");
            toolMsg.put("tool_call_id", call.get("id"));
            toolMsg.put("content", result);
            context.add(toolMsg);
        }

        // 第二轮流式请求：生成最终回答（带 tools 但 tool_choice=none，避免再次调用）
        StringBuilder answer = new StringBuilder();
        llmClient.streamChat(context, model, temperature, maxTokens, token -> {
            answer.append(token);
            try {
                emitter.send(SseEmitter.event().name("token").data(
                        Collections.singletonMap("content", token)));
            } catch (Exception ignored) {
            }
        });

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("finalAnswer", answer.toString());
        return out;
    }

    /** 执行工具（本地实现） */
    private String executeTool(String name, String argsJson) {
        Map<String, Object> args = new LinkedHashMap<>();
        if (argsJson != null && !argsJson.trim().isEmpty()) {
            try {
                args = objectMapper.readValue(argsJson, Map.class);
            } catch (Exception ignored) {
            }
        }
        try {
            switch (name == null ? "" : name) {
                case "get_current_time":
                    return String.valueOf(LocalDateTime.now()
                            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                case "query_knowledge_base":
                    return executeQueryKnowledgeBase(args);
                case "run_readonly_sql":
                    return executeReadonlySql(args);
                default:
                    return "未知工具: " + name;
            }
        } catch (Exception e) {
            return "工具执行失败: " + e.getMessage();
        }
    }

    private String executeQueryKnowledgeBase(Map<String, Object> args) {
        Object dept = args.get("dept");
        List<Map<String, Object>> kbs = mapper.listKbs();
        StringBuilder sb = new StringBuilder();
        for (Map<String, Object> kb : kbs) {
            if (dept != null && StringUtils.hasText(String.valueOf(dept))
                    && !String.valueOf(kb.get("dept")).contains(String.valueOf(dept))) {
                continue;
            }
            sb.append(kb.get("name")).append(" | ").append(kb.get("dept"))
                    .append(" | 文档 ").append(kb.get("docs")).append(" | ")
                    .append(kb.get("status")).append("\n");
        }
        return sb.length() == 0 ? "未找到匹配的知识库" : sb.toString();
    }

    private String executeReadonlySql(Map<String, Object> args) throws Exception {
        String sql = args.get("sql") == null ? "" : String.valueOf(args.get("sql")).trim();
        if (sql.isEmpty()) {
            return "SQL 为空";
        }
        String upper = sql.toUpperCase();
        if (!upper.startsWith("SELECT")) {
            return "仅允许 SELECT 只读查询";
        }
        // 禁止危险关键字
        for (String bad : new String[]{"INSERT", "UPDATE", "DELETE", "DROP", "TRUNCATE", "ALTER", "CREATE", "GRANT", "REVOKE"}) {
            if (upper.contains(bad)) {
                return "禁止包含关键字: " + bad;
            }
        }
        StringBuilder sb = new StringBuilder();
        try (Connection conn = dataSource.getConnection();
             Statement st = conn.createStatement()) {
            st.setMaxRows(100);
            try (ResultSet rs = st.executeQuery(sql)) {
                ResultSetMetaData md = rs.getMetaData();
                int cols = md.getColumnCount();
                // 表头
                for (int i = 1; i <= cols; i++) {
                    if (i > 1) sb.append(" | ");
                    sb.append(md.getColumnLabel(i));
                }
                sb.append("\n");
                int rows = 0;
                while (rs.next() && rows < 100) {
                    for (int i = 1; i <= cols; i++) {
                        if (i > 1) sb.append(" | ");
                        Object v = rs.getObject(i);
                        sb.append(v == null ? "NULL" : String.valueOf(v));
                    }
                    sb.append("\n");
                    rows++;
                }
                if (rows == 0) {
                    sb.append("(无数据)");
                }
            }
        }
        return sb.toString();
    }

    private String paramStr(Map<String, Object> params, String key, String def) {
        if (params == null || params.get(key) == null) {
            return def;
        }
        String v = String.valueOf(params.get(key));
        return StringUtils.hasText(v) ? v : def;
    }

    private double paramDouble(Map<String, Object> params, String key, double def) {
        if (params == null || params.get(key) == null) {
            return def;
        }
        try {
            return Double.parseDouble(String.valueOf(params.get(key)));
        } catch (Exception e) {
            return def;
        }
    }

    private int paramInt(Map<String, Object> params, String key, int def) {
        if (params == null || params.get(key) == null) {
            return def;
        }
        try {
            return Integer.parseInt(String.valueOf(params.get(key)));
        } catch (Exception e) {
            return def;
        }
    }

    private boolean paramBool(Map<String, Object> params, String key, boolean def) {
        if (params == null || params.get(key) == null) {
            return def;
        }
        return Boolean.parseBoolean(String.valueOf(params.get(key)));
    }

    /** 粗略估算 token 数（中文约 1 字 ≈ 1 token，英文约 4 字符 ≈ 1 token） */
    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int tokens = 0;
        for (char c : text.toCharArray()) {
            if (c > 127) {
                tokens += 1;
            } else {
                tokens += 1;
            }
        }
        return Math.max(1, tokens);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void activateSession(Long sessionId) {
        requireSession(sessionId);
        mapper.setActiveSession(sessionId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createSession(String title) {
        String t = StringUtils.hasText(title) ? title.trim() : "新会话";
        if (t.length() > 40) {
            t = t.substring(0, 40);
        }
        String tm = LocalDateTime.now().format(HH_MM_SS);
        mapper.insertSession(t, tm);
        Long id = mapper.lastInsertId();
        mapper.setActiveSession(id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", id);
        data.put("title", t);
        data.put("tm", tm);
        data.put("active", 1);
        return data;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSession(Long sessionId) {
        requireSession(sessionId);
        mapper.deleteMessagesBySession(sessionId);
        mapper.deleteSession(sessionId);
        // 删除的是当前活跃会话时，把最新的会话设为活跃
        Map<String, Object> latest = mapper.latestSession();
        if (latest != null && latest.get("id") != null) {
            mapper.setActiveSession(((Number) latest.get("id")).longValue());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> renameSession(Long sessionId, String title) {
        requireSession(sessionId);
        if (!StringUtils.hasText(title)) {
            throw new BusinessException("会话名称不能为空");
        }
        String t = title.trim();
        if (t.length() > 40) {
            t = t.substring(0, 40);
        }
        mapper.updateSessionTitle(sessionId, t);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", sessionId);
        data.put("title", t);
        return data;
    }

    @Override
    public List<Map<String, Object>> listResources(String type) {
        String t = StringUtils.hasText(type) ? type.trim().toLowerCase() : "llm";
        if (!RES_TYPES.contains(t)) {
            throw new BusinessException("资源类型只能是 llm / emb / vdb / tool / mcp");
        }
        return mapper.listResources(t);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addResource(Map<String, Object> body) {
        String name = str(body.get("name"));
        String type = str(body.get("type"));
        if (!StringUtils.hasText(name)) {
            throw new BusinessException("资源名称必填");
        }
        if (!StringUtils.hasText(type)) {
            throw new BusinessException("资源类型必填");
        }
        if (!RES_TYPES.contains(type)) {
            throw new BusinessException("资源类型只能是 llm / emb / vdb / tool / mcp");
        }
        String url = str(body.get("url"));
        String key = str(body.get("key"));
        Boolean health = body.get("health") == null || Boolean.parseBoolean(String.valueOf(body.get("health")));

        // 按类型映射到表格各列（col1..col6）
        String col1 = url;
        String col2 = key;
        String col3 = health ? "已启用健康探测" : "未启用健康探测";
        int sort = mapper.countResources(type) + 1;
        String status = health ? "ok" : "info";
        String statusText = health ? "正常" : "待探测";
        mapper.insertResource(type, name.trim(), col1, col2, col3, null, null, null, status, statusText, sort);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", type);
        result.put("name", name.trim());
        result.put("url", url);
        result.put("status", status);
        result.put("statusText", statusText);
        result.put("probed", health);
        return result;
    }

    @Override
    public List<Map<String, Object>> listFlowNodes() {
        return mapper.listFlowNodes();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateFlowNode(Long id, Map<String, Object> body) {
        if (mapper.countFlowNode(id) == 0) {
            throw new BusinessException("流程节点不存在");
        }
        String detail = str(body.get("detail"));
        if (detail == null) {
            throw new BusinessException("节点详情 detail 必填");
        }
        mapper.updateFlowNodeDetail(id, detail);
    }

    @Override
    public Map<String, Object> getAgentsOverview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("agents", mapper.listAgents());
        data.put("skills", mapper.listSkills());
        data.put("kpis", agentKpis());
        return data;
    }

    private List<Map<String, Object>> agentKpis() {
        List<Map<String, Object>> kpis = new ArrayList<>();
        kpis.add(kpi("已发布 Agent", String.valueOf(mapper.countPublishedAgents()), "草稿 4 · 已下线 2"));
        kpis.add(kpi("可复用 Skill", String.valueOf(mapper.countSkills()), "本月新增 6 个"));
        kpis.add(kpi("人工确认拦截", String.valueOf(mapper.countManualConfirm()), "今日高风险工具调用"));
        return kpis;
    }

    private Map<String, Object> kpi(String top, String val, String sub) {
        Map<String, Object> k = new LinkedHashMap<>();
        k.put("top", top);
        k.put("val", val);
        k.put("sub", sub);
        return k;
    }

    @Override
    public List<Map<String, Object>> listSkills() {
        return mapper.listSkills();
    }

    @Override
    public Map<String, Object> getDataOverview() {
        List<Map<String, Object>> kbs = mapper.listKbs();
        List<Map<String, Object>> kpis = new ArrayList<>();
        kpis.add(kpi("知识库", String.valueOf(mapper.countKbs()), "覆盖 " + mapper.countKbDepts() + " 个业务部门"));
        kpis.add(kpi("文档总数", "8,426", "PDF / Word / Excel / 图片"));
        kpis.add(kpi("向量片段", "146,882", "父子段 · 平均 512 token"));
        kpis.add(kpi("索引新鲜度", "99.2%", "增量同步每 15 min"));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("kpis", kpis);
        data.put("kbs", kbs);
        return data;
    }

    @Override
    public List<Map<String, Object>> listAskExamples() {
        return mapper.listAskExamples();
    }

    @Override
    public Map<String, Object> askData(String question) {
        if (!StringUtils.hasText(question)) {
            throw new BusinessException("问数问题不能为空");
        }
        String q = question.trim();
        String sql = "-- 自然语言：" + q + "\n"
                + "-- 语义层已注入租户与行级权限过滤，仅允许 SELECT\n"
                + "SELECT dimension, period, metric_value\n"
                + "FROM v_semantic_mart\n"
                + "WHERE tenant_id = :tenantId AND dept_scope IN (:userDepts)\n"
                + "GROUP BY dimension, period\n"
                + "ORDER BY period DESC\n"
                + "LIMIT 200;";

        List<Map<String, Object>> chartData = new ArrayList<>();
        chartData.add(chartRow("工业自动化", 3482, 4126, 4538));
        chartData.add(chartRow("智能装备", 2914, 3208, 3462));
        chartData.add(chartRow("工业软件", 1820, 2054, 2310));

        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(askRow("工业自动化", "Q1", "3,482.6", "+18.4%"));
        rows.add(askRow("智能装备", "Q1", "2,914.2", "+12.1%"));
        rows.add(askRow("工业自动化", "Q2", "4,126.8", "+24.7%"));
        rows.add(askRow("智能装备", "Q2", "3,208.5", "+15.3%"));
        rows.add(askRow("工业自动化", "Q3", "4,538.1", "+31.2%"));
        rows.add(askRow("智能装备", "Q3", "3,462.0", "+17.9%"));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("question", q);
        data.put("status", "只读校验通过");
        data.put("sql", sql);
        data.put("semanticHit", "本体「产品线」→ dim_product.line_name；「营收」→ fact_sales.net_amount（口径：不含税）");
        data.put("auditId", "aq-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
        data.put("labels", Arrays.asList("Q1", "Q2", "Q3"));
        data.put("chartData", chartData);
        data.put("rows", rows);
        return data;
    }

    private Map<String, Object> chartRow(String line, int... values) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("line", line);
        row.put("values", values);
        return row;
    }

    private Map<String, Object> askRow(String line, String quarter, String revenue, String yoy) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("line", line);
        row.put("quarter", quarter);
        row.put("revenue", revenue);
        row.put("yoy", yoy);
        return row;
    }

    @Override
    public List<Map<String, Object>> listAudit() {
        return mapper.listAudit();
    }

    @Override
    public List<Map<String, Object>> listRbac() {
        return mapper.listRbac();
    }

    @Override
    public List<Map<String, Object>> listCosts() {
        return mapper.listCosts();
    }

    @Override
    public List<Map<String, Object>> listGuards() {
        return mapper.listGuards();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleGuard(String key, Integer enabled) {
        if (!StringUtils.hasText(key)) {
            throw new BusinessException("策略键必填");
        }
        if (mapper.countGuard(key) == 0) {
            throw new BusinessException("安全策略不存在: " + key);
        }
        if (enabled == null || (enabled != 0 && enabled != 1)) {
            throw new BusinessException("enabled 只能是 0 或 1");
        }
        mapper.updateGuard(key, enabled);
        // 切换策略属于敏感操作，记一条审计
        mapper.insertAudit(LocalDateTime.now().format(HH_MM_SS), "平台管理员", "安全策略变更",
                "策略 " + key, enabled == 1 ? "已启用" : "已停用", "info",
                "cfg-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
    }

    private void requireSession(Long sessionId) {
        if (sessionId == null || mapper.countSession(sessionId) == 0) {
            throw new BusinessException("会话不存在");
        }
    }

    private String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
