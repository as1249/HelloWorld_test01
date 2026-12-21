package com.jnu.sam.repository;

import com.jnu.sam.domain.AlertRule;
import com.jnu.sam.domain.AlertType;

import java.util.List;

/**
 * 告警规则仓储。
 */
public class AlertRuleRepository extends AbstractInMemoryRepository<AlertRule> {

    public AlertRuleRepository() {
        super(AlertRule::getId);
    }

    public List<AlertRule> findByType(AlertType type) {
        return filter(rule -> rule.getType() == type);
    }

    public List<AlertRule> findEnabledByType(AlertType type) {
        return filter(rule -> rule.getType() == type && rule.isEnabled());
    }

    public List<AlertRule> findEnabled() {
        return filter(AlertRule::isEnabled);
    }
}
