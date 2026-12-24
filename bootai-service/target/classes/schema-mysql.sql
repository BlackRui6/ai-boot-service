-- =============================================================
-- BootAI 工作台 MySQL 建表脚本
-- bootai_db 需手工建（只需执行一次）：
--    CREATE DATABASE IF NOT EXISTS bootai_db
--      DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
-- =============================================================

USE bootai_db;

-- 1. 仪表盘 KPI
CREATE TABLE IF NOT EXISTS bootai_kpi (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    top         VARCHAR(64)  NOT NULL                COMMENT '指标名',
    val         VARCHAR(64)  NOT NULL                COMMENT '指标值',
    trend       VARCHAR(32)  DEFAULT NULL            COMMENT '涨跌趋势',
    tag         VARCHAR(64)  DEFAULT NULL            COMMENT '达标标签',
    sub         VARCHAR(128) DEFAULT NULL            COMMENT '副标题',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='BootAI 仪表盘指标';

-- 2. 调用量与成本趋势（按日）
CREATE TABLE IF NOT EXISTS bootai_call_trend (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    day         VARCHAR(16) NOT NULL                COMMENT '日期标签',
    calls       INT         NOT NULL                COMMENT '调用次数（千次）',
    cost        DECIMAL(10,2) NOT NULL              COMMENT '当日成本',
    sort        INT         DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='调用量与成本趋势';

-- 3. 资源组健康度
CREATE TABLE IF NOT EXISTS bootai_health (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(128) NOT NULL                COMMENT '资源组名称',
    pct         VARCHAR(16)  NOT NULL                COMMENT '可用率',
    warn        INT          DEFAULT 0               COMMENT '是否告警 0否1是',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='资源组健康度';

-- 4. 最近调用与审计动态
CREATE TABLE IF NOT EXISTS bootai_recent_call (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    call_time   VARCHAR(16)  NOT NULL                COMMENT '时间',
    app         VARCHAR(128) NOT NULL                COMMENT '应用/Agent',
    model       VARCHAR(64)  NOT NULL                COMMENT '模型',
    status      VARCHAR(32)  NOT NULL                COMMENT '状态',
    cls         VARCHAR(16)  DEFAULT 'ok'            COMMENT '状态样式 ok/warn/info/danger',
    dur         VARCHAR(16)  NOT NULL                COMMENT '耗时',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='最近调用动态';

-- 5. 对话会话
CREATE TABLE IF NOT EXISTS bootai_chat_session (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    title       VARCHAR(128) NOT NULL                COMMENT '会话标题',
    tm          VARCHAR(32)  DEFAULT NULL            COMMENT '时间',
    active      INT          DEFAULT 0               COMMENT '是否当前会话',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='对话会话';

-- 6. 对话消息
CREATE TABLE IF NOT EXISTS bootai_chat_message (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    session_id  BIGINT       NOT NULL                COMMENT '会话ID',
    role        VARCHAR(16)  NOT NULL                COMMENT '角色 user/assistant',
    content     TEXT         NOT NULL                COMMENT '消息内容',
    meta        VARCHAR(512) DEFAULT NULL            COMMENT '元信息（模型/引用/置信度等）',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='对话消息';

-- 7. AI 资源（大模型/Embedding/向量库/工具/MCP）
--   列含义：llm  col1 供应商/协议, col2 资源组, col3 健康度, col4 QPS, col5 TTFT P95, col6 今日成本
--          emb  col1 供应商/维度, col2 资源组, col3 可用性, col4 平均延迟, col5 今日向量化, col6 保留
--          vdb  col1 类型, col2 部署方式, col3 片段数, col4 检索 P95, col5 索引新鲜度, col6 保留
--          tool col1 类型, col2 权限键, col3 超时, col4 幂等, col5 今日调用, col6 保留
--          mcp  col1 协议版本, col2 传输, col3 鉴权, col4 工具数, col5 可用性, col6 保留
CREATE TABLE IF NOT EXISTS bootai_resource (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    res_type    VARCHAR(16)  NOT NULL                COMMENT '类型 llm/emb/vdb/tool/mcp',
    name        VARCHAR(128) NOT NULL                COMMENT '资源名称',
    col1        VARCHAR(64)  DEFAULT NULL            COMMENT '列1',
    col2        VARCHAR(64)  DEFAULT NULL            COMMENT '列2',
    col3        VARCHAR(64)  DEFAULT NULL            COMMENT '列3',
    col4        VARCHAR(64)  DEFAULT NULL            COMMENT '列4',
    col5        VARCHAR(64)  DEFAULT NULL            COMMENT '列5',
    col6        VARCHAR(64)  DEFAULT NULL            COMMENT '列6',
    status      VARCHAR(16)  DEFAULT 'ok'            COMMENT '状态样式',
    status_text VARCHAR(32)  DEFAULT '正常'           COMMENT '状态文字',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI 资源';

-- 8. 编排流程节点
CREATE TABLE IF NOT EXISTS bootai_flow_node (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    title       VARCHAR(64)  NOT NULL                COMMENT '节点标题',
    node_type   VARCHAR(32)  NOT NULL                COMMENT '节点类型 START/GUARD/RAG/LLM/TOOL/END',
    icon        VARCHAR(8)   DEFAULT NULL            COMMENT '图标字符',
    description VARCHAR(128) DEFAULT NULL            COMMENT '描述',
    detail      VARCHAR(512) DEFAULT NULL            COMMENT '详情',
    pos_left    INT          DEFAULT 0               COMMENT '画布 left',
    pos_top     INT          DEFAULT 0               COMMENT '画布 top',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='编排流程节点';

-- 9. 智能体
CREATE TABLE IF NOT EXISTS bootai_agent (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    title       VARCHAR(128) NOT NULL                COMMENT '名称',
    tag         VARCHAR(32)  DEFAULT NULL            COMMENT '标签',
    tag_cls     VARCHAR(16)  DEFAULT 'ok'            COMMENT '标签样式',
    description VARCHAR(512) DEFAULT NULL            COMMENT '描述',
    meta1       VARCHAR(256) DEFAULT NULL            COMMENT '元信息1',
    meta2       VARCHAR(256) DEFAULT NULL            COMMENT '元信息2',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='智能体';

-- 10. Skill 技能库
CREATE TABLE IF NOT EXISTS bootai_skill (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(128) NOT NULL                COMMENT '技能名',
    cat         VARCHAR(32)  DEFAULT NULL            COMMENT '分类',
    tool        VARCHAR(128) DEFAULT NULL            COMMENT '依赖工具',
    calls       VARCHAR(32)  DEFAULT NULL            COMMENT '调用次数',
    pass_rate   VARCHAR(16)  DEFAULT NULL            COMMENT '评测通过率',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Skill 技能库';

-- 11. 知识库
CREATE TABLE IF NOT EXISTS bootai_kb (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(128) NOT NULL                COMMENT '知识库名',
    dept        VARCHAR(64)  DEFAULT NULL            COMMENT '所属部门',
    docs        VARCHAR(32)  DEFAULT NULL            COMMENT '文档数',
    vdb         VARCHAR(64)  DEFAULT NULL            COMMENT '向量库',
    emb         VARCHAR(64)  DEFAULT NULL            COMMENT 'Embedding',
    status      VARCHAR(32)  DEFAULT NULL            COMMENT '索引状态',
    status_cls  VARCHAR(16)  DEFAULT 'ok'            COMMENT '状态样式',
    search_cnt  VARCHAR(32)  DEFAULT NULL            COMMENT '近7日检索',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库';

-- 12. 审计日志
CREATE TABLE IF NOT EXISTS bootai_audit (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    log_time    VARCHAR(16)  NOT NULL                COMMENT '时间',
    operator    VARCHAR(64)  NOT NULL                COMMENT '操作人',
    event       VARCHAR(64)  NOT NULL                COMMENT '事件类型',
    target      VARCHAR(128) NOT NULL                COMMENT '对象',
    result      VARCHAR(32)  NOT NULL                COMMENT '结果',
    cls         VARCHAR(16)  DEFAULT 'ok'            COMMENT '样式',
    trace       VARCHAR(256) DEFAULT NULL            COMMENT 'TraceId/说明',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='审计日志';

-- 13. 角色权限
CREATE TABLE IF NOT EXISTS bootai_rbac (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    role        VARCHAR(64)  NOT NULL                COMMENT '角色',
    menu        VARCHAR(128) DEFAULT NULL            COMMENT '菜单权限',
    api         VARCHAR(128) DEFAULT NULL            COMMENT '接口权限',
    scope       VARCHAR(64)  DEFAULT NULL            COMMENT '数据范围',
    tool        VARCHAR(64)  DEFAULT NULL            COMMENT '高风险工具',
    users       VARCHAR(16)  DEFAULT NULL            COMMENT '用户数',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色权限';

-- 14. 成本账单
CREATE TABLE IF NOT EXISTS bootai_cost (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    dept        VARCHAR(128) NOT NULL                COMMENT '部门/应用',
    calls       VARCHAR(32)  DEFAULT NULL            COMMENT '今日调用',
    in_tok      VARCHAR(32)  DEFAULT NULL            COMMENT '输入 Token',
    out_tok     VARCHAR(32)  DEFAULT NULL            COMMENT '输出 Token',
    cache       VARCHAR(16)  DEFAULT NULL            COMMENT '缓存命中',
    cost        VARCHAR(32)  DEFAULT NULL            COMMENT '今日成本',
    budget      INT          DEFAULT 0               COMMENT '预算进度%',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='成本账单';

-- 15. 安全策略开关
CREATE TABLE IF NOT EXISTS bootai_guard (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    guard_key   VARCHAR(32)  NOT NULL                COMMENT '策略键',
    title       VARCHAR(64)  NOT NULL                COMMENT '策略名',
    description VARCHAR(256) DEFAULT NULL            COMMENT '说明',
    enabled     INT          DEFAULT 1               COMMENT '是否启用 1是0否',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='安全策略';

-- 16. 问数示例
CREATE TABLE IF NOT EXISTS bootai_askdata_example (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    question    VARCHAR(256) NOT NULL                COMMENT '示例问题',
    sort        INT          DEFAULT 0               COMMENT '排序',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='问数示例';

-- ===================== 初始化数据（幂等） =====================

INSERT IGNORE INTO bootai_kpi (id, top, val, trend, tag, sub, sort) VALUES
(1, '今日模型调用', '128,460', '↑ 12.4%', NULL, '较昨日', 1),
(2, '今日 Token 成本', '¥1,842.60', '↓ 6.8%', NULL, '缓存省 ¥134', 2),
(3, 'TTFT P95', '1.24 s', NULL, '达标 ≤ 2.0 s', NULL, 3),
(4, '缓存命中率', '38.6%', '↑ 3.2%', NULL, '近 7 日', 4),
(5, '活跃 Agent / Skill', '12 / 47', NULL, NULL, '4 个应用正在运行', 5),
(6, '知识文档 / 片段', '8,426', NULL, NULL, '索引新鲜度 99.2%', 6);

INSERT IGNORE INTO bootai_call_trend (id, day, calls, cost, sort) VALUES
(1, '12/17', 98, 1820.00, 1),
(2, '12/18', 104, 1790.00, 2),
(3, '12/19', 111, 1940.00, 3),
(4, '12/20', 108, 1880.00, 4),
(5, '12/21', 119, 2010.00, 5),
(6, '12/22', 125, 1975.00, 6),
(7, '12/23', 128, 1842.00, 7);

INSERT IGNORE INTO bootai_health (id, name, pct, warn, sort) VALUES
(1, 'prod-primary（DeepSeek / Qwen）', '99.98%', 0, 1),
(2, 'intranet-llm（Ollama 内网）', '99.94%', 0, 2),
(3, 'embedding-group', '100%', 0, 3),
(4, 'cloud-anthropic', '97.20%', 1, 4),
(5, 'vllm-r1（推理组）', '99.81%', 0, 5);

INSERT IGNORE INTO bootai_recent_call (id, call_time, app, model, status, cls, dur, sort) VALUES
(1, '11:17:31', '合同审查 Agent', 'DeepSeek-V3.2', '成功', 'ok', '1.42s', 1),
(2, '11:17:22', '智能问数 · 生产月报', 'Qwen3-Max', '成功', 'ok', '2.08s', 2),
(3, '11:16:58', '设备检修助手', 'qwen3:32b（内网）', '人工确认', 'info', '8.30s', 3),
(4, '11:16:40', 'cloud-anthropic', 'Claude Sonnet 4.5', '降级切换', 'warn', '15.0s', 4),
(5, '11:16:12', '政策问答应用', 'DeepSeek-V3.2', '成功', 'ok', '0.96s', 5);

INSERT IGNORE INTO bootai_chat_session (id, title, tm, active, sort) VALUES
(1, '设备检修规程问答', '11:12 · AgentRAG', 1, 1),
(2, '合同违约责任条款核对', '10:48 · 合同审查 Agent', 0, 2),
(3, '上半年产能数据问数', '10:21 · 智能问数', 0, 3),
(4, '提示词注入防护测试', '09:55 · 安全评测', 0, 4),
(5, 'MCP 工具连通性验证', '昨天 17:30', 0, 5);

INSERT IGNORE INTO bootai_chat_message (id, session_id, role, content, meta, sort) VALUES
(1, 1, 'user', '设备停机检修前，必须先做哪些安全确认？请给出规程依据。', NULL, 1),
(2, 1, 'assistant', '根据《设备检修规程》第 4.2 条，停机前须依次完成：① 泄压与残余能量释放；② 断电并挂牌上锁（LOTO）；③ 气体检测与通风确认；④ 检修票签发与双人复核[1]。若涉及有限空间，还需按第 5.1 条补充氧含量与有害气体检测[2]。', '模型 DeepSeek-V3.2|引用 2 处|置信度 0.91|TTFT 412ms · 1.38s|1,842 tok · ¥0.0043|缓存命中', 2);

INSERT IGNORE INTO bootai_resource (id, res_type, name, col1, col2, col3, col4, col5, col6, status, status_text, sort) VALUES
(1, 'llm', 'DeepSeek-V3.2', 'DeepSeek · OpenAI 兼容', 'prod-primary', '99.98%', '42.6', '0.92s', '¥418.20', 'ok', '正常', 1),
(2, 'llm', 'Qwen3-Max', '通义百炼 · OpenAI 兼容', 'prod-primary', '99.95%', '18.2', '1.18s', '¥286.40', 'ok', '正常', 2),
(3, 'llm', 'qwen3:32b', 'Ollama · 内网私有', 'intranet-llm', '99.94%', '11.4', '1.36s', '¥0.00', 'ok', '内网', 3),
(4, 'llm', 'DeepSeek-R1', 'vLLM · 内网推理', 'vllm-r1', '99.81%', '3.8', '2.41s', '¥0.00', 'info', '推理组', 4),
(5, 'llm', 'Claude Sonnet 4.5', 'Anthropic · 专线', 'cloud-anthropic', '97.20%', '2.1', '15.0s', '¥112.80', 'warn', '已隔离', 5),
(11, 'emb', 'bge-m3', '内网自建 · 1024d', 'embedding-group', '100%', '24ms', '48,210', NULL, 'ok', '正常', 11),
(12, 'emb', 'text-embedding-3-small', 'OpenAI · 1536d', 'cloud-emb', '99.97%', '86ms', '12,904', NULL, 'ok', '正常', 12),
(13, 'emb', 'Cohere embed-v4', 'Cohere · 1024d', 'cloud-emb', '99.90%', '112ms', '2,140', NULL, 'ok', '正常', 13),
(21, 'vdb', 'PGVector 主集群', 'PostgreSQL/PGVector', '内网', '112,480', '38ms', '99.4%', NULL, 'ok', '正常', 21),
(22, 'vdb', 'Milvus 政策库', 'Milvus', '内网', '24,106', '52ms', '99.0%', NULL, 'ok', '正常', 22),
(23, 'vdb', 'Qdrant 培训库', 'Qdrant', '内网', '10,296', '29ms', '98.8%', NULL, 'ok', '正常', 23),
(31, 'tool', 'workorder.create', 'HTTP / MCP', 'tool:workorder:write', '10s', '✓', '312', NULL, 'info', '需确认', 31),
(32, 'tool', 'erp.order.query', 'HTTP / MCP', 'tool:erp:read', '5s', '—', '8,420', NULL, 'ok', '正常', 32),
(33, 'tool', 'sql.readonly.run', 'JDBC 只读', 'tool:data:read', '30s', '—', '924', NULL, 'ok', '正常', 33),
(34, 'tool', 'doc.tika.extract', '本地 Java', 'tool:doc:parse', '60s', '✓', '3,412', NULL, 'ok', '正常', 34),
(35, 'tool', 'mail.send', 'HTTP', 'tool:mail:write', '10s', '✓', '14', NULL, 'info', '需确认', 35),
(36, 'tool', 'url.fetch', 'HTTP 出站', 'tool:url:fetch', '8s', '—', '186', NULL, 'ok', '白名单', 36),
(41, 'mcp', 'ERP 只读服务', '2026-07-28', 'Streamable HTTP', 'OAuth2', '12', '99.96%', NULL, 'ok', '正常', 41),
(42, 'mcp', '工单中心', '2025-11-25', 'Streamable HTTP', 'OAuth2', '8', '99.91%', NULL, 'ok', '正常', 42),
(43, 'mcp', '知识图谱网关', '2026-07-28', 'Streamable HTTP', 'JWT', '5', '99.98%', NULL, 'ok', '正常', 43),
(44, 'mcp', '外部搜索（禁用）', '2025-11-25', 'STDIO', '—', '3', '—', NULL, 'muted', '未启用', 44);

INSERT IGNORE INTO bootai_flow_node (id, title, node_type, icon, description, detail, pos_left, pos_top, sort) VALUES
(1, '合同输入', 'START', 'In', 'PDF / Word 解析', '接收合同文本与业务类型，校验大小 ≤ 20MB 与文件类型白名单', 18, 150, 1),
(2, '输入护栏', 'GUARD', '✓', '脱敏 · 注入检测', '提示注入检测 + PII 脱敏 + 租户权限校验', 226, 150, 2),
(3, '法规条款检索', 'RAG', 'R', '混合检索 + Rerank', '从「合同合规库」混合检索，服务端硬注入租户与部门权限过滤，Top-K=6 + Rerank', 432, 150, 3),
(4, '风险识别推理', 'LLM', 'AI', 'Structured Output', 'DeepSeek-V3.2 · temperature=0.2 · 结构化输出 ContractRiskResult', 638, 150, 4),
(5, '法务人工确认', 'TOOL', 'T', '高风险写操作拦截', '高风险条款触发法务人工确认（Tool Call Confirmation），记录审批意见', 638, 260, 5),
(6, '报告输出与审计', 'END', 'Out', '引用溯源 · 落账', '输出带引用编号的风险报告，记录 Token 成本与完整审计事件', 748, 340, 6);

INSERT IGNORE INTO bootai_agent (id, title, tag, tag_cls, description, meta1, meta2, sort) VALUES
(1, '合同审查 Agent', '已发布', 'ok', '识别违约、赔偿、管辖等高风险条款，输出带引用的结构化审查报告。', '模型 DeepSeek-V3.2 · 工具 3 · 知识库 1', '近 7 日调用 3,412 · 成功率 99.4%', 1),
(2, '设备检修助手', '已发布', 'ok', '基于内网知识库与 SOP 解答检修步骤，涉及写操作触发人工确认。', '模型 qwen3:32b（内网）· MCP 2 · 知识库 2', '近 7 日调用 1,876 · 成功率 99.8%', 2),
(3, '智能问数 Agent', '灰度 30%', 'warn', '基于企业本体语义层生成只读 SQL，经从库执行并输出图表与审计记录。', '模型 Qwen3-Max · 只读数据源 3', '近 7 日调用 924 · 语义命中率 88.6%', 3);

INSERT IGNORE INTO bootai_skill (id, name, cat, tool, calls, pass_rate, sort) VALUES
(1, '合同违约条款抽取', '法务', 'Tika 解析 / 结构化输出', '3,412', '96.2%', 1),
(2, 'LOTO 上锁步骤校验', '制造', 'SOP 检索 / 规则校验', '1,876', '98.1%', 2),
(3, '只读 SQL 安全校验', '数据', '本体语义层 / 只读从库', '924', '99.3%', 3),
(4, 'PII 脱敏与合规复核', '安全', '脱敏引擎 / 审核模型', '12,640', '99.7%', 4);

INSERT IGNORE INTO bootai_kb (id, name, dept, docs, vdb, emb, status, status_cls, search_cnt, sort) VALUES
(1, '设备检修规程 SOP-M-042', '设备维护部', '1,284', 'PGVector（内网）', 'bge-m3', '已同步', 'ok', '4,218', 1),
(2, '合同合规库', '法务部', '4,218', 'PGVector（内网）', 'bge-m3', '已同步', 'ok', '8,904', 2),
(3, '政务政策库', '综合办公室', '1,062', 'Milvus', 'text-embedding-3', '已同步', 'ok', '2,341', 3),
(4, '财务报表库', '财务部', '862', 'PGVector（内网）', 'bge-m3', '增量索引中 68%', 'warn', '1,604', 4),
(5, '培训教材库', '人力资源部', '740', 'Qdrant', 'bge-m3', '已同步', 'ok', '982', 5),
(6, '招投标资料库', '采购部', '260', 'PGVector（内网）', 'bge-m3', '已同步', 'ok', '416', 6);

INSERT IGNORE INTO bootai_audit (id, log_time, operator, event, target, result, cls, trace, sort) VALUES
(1, '11:16:58', '张工（设备维护部）', '高风险工具确认', '工单系统·创建检修单', '已批准', 'info', 'tr-8f21c0 · 参数已校验', 1),
(2, '11:16:40', '网关自动', '模型降级切换', 'cloud-anthropic → prod-primary', '已降级', 'warn', 'tr-7a09bd · 连续 3 次超时', 2),
(3, '11:15:12', '安全策略引擎', 'SSRF 阻断', 'URL 抓取工具 → 169.254.169.254', '已阻断', 'danger', 'tr-6c33e1 · 云元数据地址', 3),
(4, '11:12:07', '李经理（法务部）', '提示词版本发布', '合同审查 v2.3 → 灰度 30%', '成功', 'ok', 'cfg-20261223-04', 4),
(5, '10:58:31', '王工（财务部）', '问数导出 CSV', '生产月报 · 128 行', '成功', 'ok', 'aq-20261223-0917', 5),
(6, '10:41:19', '安全策略引擎', '提示注入拦截', '对话会话 s-2c81fe', '已拦截', 'danger', 'tr-5d12aa · 角色覆盖攻击', 6);

INSERT IGNORE INTO bootai_rbac (id, role, menu, api, scope, tool, users, sort) VALUES
(1, '超级管理员', '全部', '全部', '全租户', '需双人审批', '2', 1),
(2, '平台管理员', '资源/知识/应用/审计', '管理 API', '本租户', '禁止', '5', 2),
(3, '业务开发', '能力中心/编排', 'Chat / RAG / Agent', '本部门', '需人工确认', '28', 3),
(4, '业务用户', '智能应用/问数', '问答 API', '本部门行级', '禁止', '186', 4),
(5, '审计员', '审计/成本（只读）', '只读', '全租户只读', '禁止', '3', 5);

INSERT IGNORE INTO bootai_cost (id, dept, calls, in_tok, out_tok, cache, cost, budget, sort) VALUES
(1, '法务部 · 合同审查 Agent', '42,180', '18.4M', '3.1M', '41.2%', '¥628.40', 63, 1),
(2, '设备维护部 · 检修助手', '31,260', '12.1M', '2.4M', '46.8%', '¥412.90', 41, 2),
(3, '财务部 · 智能问数', '18,904', '7.6M', '1.2M', '28.4%', '¥296.15', 59, 3),
(4, '综合办 · 政策问答', '22,110', '9.2M', '1.8M', '37.1%', '¥314.20', 31, 4),
(5, '平台公共 / 评测', '14,006', '5.4M', '0.9M', '22.6%', '¥190.95', 19, 5);

INSERT IGNORE INTO bootai_guard (id, guard_key, title, description, enabled, sort) VALUES
(1, 'in', '输入护栏', '提示注入检测 / 长度上限 / 角色隔离', 1, 1),
(2, 'pii', 'PII 脱敏', '手机号 / 身份证 / 银行卡 / 自定义词典', 1, 2),
(3, 'log', 'Prompt 日志最小化', '生产默认不落明文（防 CVE-2026-59337）', 1, 3),
(4, 'ssrf', '出站白名单 / SSRF 防护', '阻断内网段与云元数据地址', 1, 4),
(5, 'tool', '高风险工具人工确认', '写操作 / 资金 / 外发类强制审批', 1, 5),
(6, 'limit', '单轮工具上限', '最多 8 次，超出终止并输出可解释状态', 1, 6),
(7, 'doc', '文档解析资源限额', '单文件 ≤ 20MB / 500 页 / 60s（防 CVE-2026-59338）', 1, 7);

INSERT IGNORE INTO bootai_askdata_example (id, question, sort) VALUES
(1, '工单平均处理时长', 1),
(2, '库存周转率 Top5', 2),
(3, '合同审查耗时', 3);
