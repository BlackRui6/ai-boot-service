package com.example.bootai.controller;

import com.example.bootai.service.BootAiService;
import com.example.common.BusinessException;
import com.example.common.Result;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * BootAI 工作台接口
 *   仪表盘      GET    /bootai/dashboard
 *   会话列表    GET    /bootai/chat/sessions
 *   消息列表    GET    /bootai/chat/sessions/{id}/messages
 *   发送消息    POST   /bootai/chat/sessions/{id}/messages
 *   切换会话    PUT    /bootai/chat/sessions/{id}/active
 *   资源列表    GET    /bootai/resources?type=llm
 *   新增资源    POST   /bootai/resources
 *   流程节点    GET    /bootai/flow/nodes
 *   保存节点    PUT    /bootai/flow/nodes/{id}
 *   Agent 总览  GET    /bootai/agents/overview
 *   Skill 列表  GET    /bootai/agents/skills
 *   数据中心    GET    /bootai/data/overview
 *   问数示例    GET    /bootai/askdata/examples
 *   执行问数    POST   /bootai/askdata/query
 *   审计日志    GET    /bootai/admin/audit
 *   角色权限    GET    /bootai/admin/rbac
 *   成本账单    GET    /bootai/admin/cost
 *   安全策略    GET    /bootai/admin/guards
 *   切换策略    PUT    /bootai/admin/guards/{key}
 */
@RestController
@RequestMapping("/bootai")
public class BootAiController {

    private final BootAiService bootAiService;

    public BootAiController(BootAiService bootAiService) {
        this.bootAiService = bootAiService;
    }

    // ===== 仪表盘 =====
    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        return Result.success(bootAiService.getDashboard());
    }

    // ===== 能力中心（Chat） =====
    @GetMapping("/chat/sessions")
    public Result<List<Map<String, Object>>> sessions() {
        return Result.success(bootAiService.listSessions());
    }

    /** 新建会话 */
    @PostMapping("/chat/sessions")
    public Result<Map<String, Object>> createSession(@RequestBody(required = false) Map<String, Object> body) {
        String title = body == null || body.get("title") == null ? null : String.valueOf(body.get("title"));
        return Result.success(bootAiService.createSession(title));
    }

    /** 删除会话（同时删除其消息） */
    @DeleteMapping("/chat/sessions/{id}")
    public Result<Void> deleteSession(@PathVariable Long id) {
        bootAiService.deleteSession(id);
        return Result.success();
    }

    /** 修改会话名称 */
    @PutMapping("/chat/sessions/{id}")
    public Result<Map<String, Object>> renameSession(@PathVariable Long id,
                                                     @RequestBody Map<String, Object> body) {
        String title = body == null || body.get("title") == null ? null : String.valueOf(body.get("title"));
        return Result.success(bootAiService.renameSession(id, title));
    }

    @GetMapping("/chat/sessions/{id}/messages")
    public Result<List<Map<String, Object>>> messages(@PathVariable Long id) {
        return Result.success(bootAiService.listMessages(id));
    }

    @PostMapping("/chat/sessions/{id}/messages")
    public Result<Map<String, Object>> send(@PathVariable Long id,
                                            @RequestBody Map<String, Object> body) {
        String content = body.get("content") == null ? null : String.valueOf(body.get("content"));
        return Result.success(bootAiService.sendMessage(id, content));
    }

    /**
     * 流式对话（SSE）
     * 请求体：{ sessionId, content, params: { model, temperature, kb, topk, rag, inject, pii, tool, cache, moderate } }
     * 返回 text/event-stream，事件：token（增量内容）/ done（完成元信息）/ error
     */
    @PostMapping(value = "/chat/stream", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter stream(@RequestBody Map<String, Object> body) {
        Long sessionId = body.get("sessionId") == null ? null : Long.valueOf(String.valueOf(body.get("sessionId")));
        String content = body.get("content") == null ? null : String.valueOf(body.get("content"));
        @SuppressWarnings("unchecked")
        Map<String, Object> params = body.get("params") instanceof Map
                ? (Map<String, Object>) body.get("params") : null;
        SseEmitter emitter = new SseEmitter(120_000L);
        bootAiService.streamChat(sessionId, content, params, emitter);
        return emitter;
    }

    @PutMapping("/chat/sessions/{id}/active")
    public Result<Void> activate(@PathVariable Long id) {
        bootAiService.activateSession(id);
        return Result.success();
    }

    // ===== 资源中心 =====
    @GetMapping("/resources")
    public Result<List<Map<String, Object>>> resources(@RequestParam(defaultValue = "llm") String type) {
        return Result.success(bootAiService.listResources(type));
    }

    @PostMapping("/resources")
    public Result<Map<String, Object>> addResource(@RequestBody Map<String, Object> body) {
        return Result.success(bootAiService.addResource(body));
    }

    // ===== 应用编排 =====
    @GetMapping("/flow/nodes")
    public Result<List<Map<String, Object>>> flowNodes() {
        return Result.success(bootAiService.listFlowNodes());
    }

    @PutMapping("/flow/nodes/{id}")
    public Result<Void> updateFlowNode(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        bootAiService.updateFlowNode(id, body);
        return Result.success();
    }

    // ===== 智能体与 Skill =====
    @GetMapping("/agents/overview")
    public Result<Map<String, Object>> agentsOverview() {
        return Result.success(bootAiService.getAgentsOverview());
    }

    @GetMapping("/agents/skills")
    public Result<List<Map<String, Object>>> skills() {
        return Result.success(bootAiService.listSkills());
    }

    // ===== 智能数据中心 =====
    @GetMapping("/data/overview")
    public Result<Map<String, Object>> dataOverview() {
        return Result.success(bootAiService.getDataOverview());
    }

    // ===== 本体与智能问数 =====
    @GetMapping("/askdata/examples")
    public Result<List<Map<String, Object>>> askExamples() {
        return Result.success(bootAiService.listAskExamples());
    }

    @PostMapping("/askdata/query")
    public Result<Map<String, Object>> ask(@RequestBody Map<String, Object> body) {
        String question = body.get("question") == null ? null : String.valueOf(body.get("question"));
        return Result.success(bootAiService.askData(question));
    }

    // ===== 系统管理与审计 =====
    @GetMapping("/admin/audit")
    public Result<List<Map<String, Object>>> audit() {
        return Result.success(bootAiService.listAudit());
    }

    @GetMapping("/admin/rbac")
    public Result<List<Map<String, Object>>> rbac() {
        return Result.success(bootAiService.listRbac());
    }

    @GetMapping("/admin/cost")
    public Result<List<Map<String, Object>>> cost() {
        return Result.success(bootAiService.listCosts());
    }

    @GetMapping("/admin/guards")
    public Result<List<Map<String, Object>>> guards() {
        return Result.success(bootAiService.listGuards());
    }

    @PutMapping("/admin/guards/{key}")
    public Result<Void> toggleGuard(@PathVariable String key, @RequestBody Map<String, Object> body) {
        Object v = body.get("enabled");
        Integer enabled;
        if (v == null) {
            throw new BusinessException("enabled 必填");
        }
        try {
            enabled = Integer.valueOf(String.valueOf(v));
        } catch (NumberFormatException e) {
            throw new BusinessException("enabled 只能是 0 或 1");
        }
        bootAiService.toggleGuard(key, enabled);
        return Result.success();
    }
}
