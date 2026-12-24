package com.example.bootai.service.impl;

import com.example.bootai.mapper.BootAiMapper;
import com.example.bootai.service.BootAiService;
import com.example.common.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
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

    private final BootAiMapper mapper;

    public BootAiServiceImpl(BootAiMapper mapper) {
        this.mapper = mapper;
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

        // 占位回答：接入真实 LLM 后替换为 ChatClient 调用
        String reply = "已依据授权知识库完成检索与护栏校验。针对「" + content.trim()
                + "」，规程第 4.2 条要求执行泄压、断电挂牌上锁（LOTO）与双人复核。高风险操作须经人工确认后执行。";
        String meta = "模型 DeepSeek-V3.2|引用 1 处|置信度 0.88|TTFT 386ms|安全护栏通过";
        mapper.insertMessage(sessionId, "assistant", reply, meta, userSort + 1);

        // 返回该会话的最新消息列表，前端可直接覆盖渲染
        List<Map<String, Object>> messages = mapper.listMessages(sessionId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sessionId", sessionId);
        result.put("messages", messages);
        result.put("reply", messages.isEmpty() ? reply : messages.get(messages.size() - 1).get("content"));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void activateSession(Long sessionId) {
        requireSession(sessionId);
        mapper.setActiveSession(sessionId);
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
