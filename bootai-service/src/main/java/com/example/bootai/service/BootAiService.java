package com.example.bootai.service;

import java.util.Map;

/**
 * BootAI 工作台业务接口
 * 每个方法对应前端一个页面 / Tab 需要的数据块
 */
public interface BootAiService {

    /** 仪表盘：KPI + 近7日趋势 + 资源组健康度 + 最近调用 */
    Map<String, Object> getDashboard();

    /** 能力中心：会话列表 */
    java.util.List<Map<String, Object>> listSessions();

    /** 能力中心：某会话的消息列表 */
    java.util.List<Map<String, Object>> listMessages(Long sessionId);

    /** 能力中心：发送一条消息（同步：调用真实大模型，写入用户问题 + 回答，返回新消息） */
    Map<String, Object> sendMessage(Long sessionId, String content);

    /**
     * 能力中心：流式对话（SSE）
     * 事件：token（增量内容）/ done（完成，带元信息）/ error（出错）
     *
     * @param sessionId 会话ID
     * @param content   用户输入
     * @param params    推理参数：model、temperature、kb、topk、开关 rag/inject/pii/tool/cache/moderate
     * @param emitter   SSE 发射器
     */
    void streamChat(Long sessionId, String content, Map<String, Object> params,
                    org.springframework.web.servlet.mvc.method.annotation.SseEmitter emitter);

    /** 能力中心：切换当前会话 */
    void activateSession(Long sessionId);

    /** 能力中心：新建会话 */
    Map<String, Object> createSession(String title);

    /** 能力中心：删除会话（同时删除其消息） */
    void deleteSession(Long sessionId);

    /** 能力中心：修改会话名称 */
    Map<String, Object> renameSession(Long sessionId, String title);

    /** 资源中心：按类型查询资源 */
    java.util.List<Map<String, Object>> listResources(String type);

    /** 资源中心：新增资源 */
    Map<String, Object> addResource(Map<String, Object> body);

    /** 应用编排：流程节点 */
    java.util.List<Map<String, Object>> listFlowNodes();

    /** 应用编排：保存节点配置 */
    void updateFlowNode(Long id, Map<String, Object> body);

    /** 智能体中心：Agent 卡片 + KPI */
    Map<String, Object> getAgentsOverview();

    /** 智能体中心：Skill 技能库 */
    java.util.List<Map<String, Object>> listSkills();

    /** 智能数据中心：知识库列表 + KPI */
    Map<String, Object> getDataOverview();

    /** 问数：示例问题 */
    java.util.List<Map<String, Object>> listAskExamples();

    /** 问数：执行自然语言问数（占位：生成只读 SQL 与示例结果） */
    Map<String, Object> askData(String question);

    /** 系统管理：审计日志 */
    java.util.List<Map<String, Object>> listAudit();

    /** 系统管理：角色权限 */
    java.util.List<Map<String, Object>> listRbac();

    /** 系统管理：成本账单 */
    java.util.List<Map<String, Object>> listCosts();

    /** 系统管理：安全策略开关 */
    java.util.List<Map<String, Object>> listGuards();

    /** 系统管理：切换安全策略开关 */
    void toggleGuard(String key, Integer enabled);
}
