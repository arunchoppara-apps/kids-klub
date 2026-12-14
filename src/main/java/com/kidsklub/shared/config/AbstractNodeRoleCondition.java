package com.kidsklub.shared.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

abstract class AbstractNodeRoleCondition implements Condition {

    private final NodeRole required;

    protected AbstractNodeRoleCondition(NodeRole required) {
        this.required = required;
    }

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        String raw = context.getEnvironment().getProperty("kidsklub.node.roles", "web,worker");
        return KidsKlubProperties.NodeRoles.parse(raw).contains(required);
    }
}