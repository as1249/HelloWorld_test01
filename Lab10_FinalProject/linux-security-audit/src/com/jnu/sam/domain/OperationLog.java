package com.jnu.sam.domain;

import com.jnu.sam.common.Checks;
import com.jnu.sam.common.Ids;

import java.time.Instant;

/**
 * 审计操作日志。
 *
 * <p>记录「谁在什么时间对什么对象做了什么」，与业务日志分离，
 * 用于满足等保审计要求，也是「记录操作日志」包含用例的落地实现。</p>
 */
public class OperationLog {

    private final String id;
    private final String actorId;
    private final String actorName;
    private final String action;
    private final String targetType;
    private final String targetId;
    private final String detail;
    private final String result;
    private final Instant createdAt;

    private OperationLog(String id, String actorId, String actorName, String action,
                         String targetType, String targetId, String detail,
                         String result, Instant createdAt) {
        this.id = id;
        this.actorId = actorId;
        this.actorName = actorName;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.detail = detail;
        this.result = result;
        this.createdAt = createdAt;
    }

    public static OperationLog of(SysUser actor, String action, String targetType,
                                  String targetId, String detail) {
        return create(actor, action, targetType, targetId, detail, "SUCCESS");
    }

    public static OperationLog failure(SysUser actor, String action, String targetType,
                                       String detail, String result) {
        return create(actor, action, targetType, null, detail, result);
    }

    public static OperationLog system(String action, String detail) {
        return new OperationLog(Ids.next("OPLOG"), "SYSTEM", "系统任务",
                Checks.requireText(action, "操作类型"), "SYSTEM", null, detail, "SUCCESS", Instant.now());
    }

    private static OperationLog create(SysUser actor, String action, String targetType,
                                       String targetId, String detail, String result) {
        SysUser user = Checks.requireNotNull(actor, "操作人");
        return new OperationLog(Ids.next("OPLOG"), user.getId(), user.getDisplayName(),
                Checks.requireText(action, "操作类型"), targetType, targetId,
                detail, result, Instant.now());
    }

    public String getId() { return id; }
    public String getActorId() { return actorId; }

    public String getActorName() { return actorName; }
    public String getAction() { return action; }

    public String getTargetType() { return targetType; }
    public String getTargetId() { return targetId; }

    public String getDetail() { return detail; }
    public String getResult() { return result; }

    public Instant getCreatedAt() { return createdAt; }

    @Override
    public String toString() {
        return actorName + " " + action + " " + detail;
    }
}
